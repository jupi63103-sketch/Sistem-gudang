package com.example.data

import com.example.model.Category
import com.example.model.GoodsReceiving
import com.example.model.HotelConstants
import com.example.model.InventoryItem
import com.example.model.OpnameItem
import com.example.model.PurchaseRequest
import com.example.model.StockMovement
import com.example.model.StockOpname
import com.example.model.StockRequest
import com.example.model.StockRequestItem
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.util.generateDocNumber
import com.example.util.todayIsoDate
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class HotelRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus login dengan Google terlebih dahulu.")

    private fun <T> Flow<T>.logFirestoreErrors(path: String, op: OperationType, uid: String): Flow<T> =
        this.catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val ex = fsError ?: (error as? Exception)
            if (ex != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(ex, op, path)
            }
            throw error
        }

    // --- 1. User Profiles & RBAC ---
    suspend fun ensureUserProfile(user: FirebaseUser): Result<UserProfile> {
        val docPath = "users/${user.uid}"
        return try {
            val docRef = db.collection("users").document(user.uid)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (existing != null) return Result.success(existing)
            }
            val isOwner = user.email?.equals(HotelConstants.BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true) == true &&
                user.isEmailVerified
            val role = if (isOwner) UserRole.KEPALA_GUDANG else UserRole.MENUNGGU_VERIFIKASI
            val active = isOwner
            val displayName = user.displayName?.takeIf { it.isNotBlank() }
                ?: user.email?.substringBefore("@")
                ?: "Staf Hotel"
            val payload = mapOf(
                "uid" to user.uid,
                "displayName" to displayName.take(100),
                "email" to (user.email ?: "staf@hotel.local").take(160),
                "photoUrl" to user.photoUrl?.toString()?.take(600),
                "role" to role.raw,
                "department" to if (isOwner) "Gudang" else null,
                "active" to active,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            val created = docRef.get().await()
                .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: UserProfile(
                    id = user.uid,
                    uid = user.uid,
                    displayName = displayName,
                    email = user.email ?: "",
                    role = role.raw,
                    active = active
                )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeMyProfile(uid: String): Flow<UserProfile?> =
        db.collection("users").document(uid)
            .snapshots()
            .map { snap -> snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logFirestoreErrors("users/$uid", OperationType.GET, uid)

    fun observeAllUsers(uid: String): Flow<List<UserProfile>> =
        db.collection("users")
            .snapshots()
            .map { snap ->
                snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareBy<UserProfile> { it.active }.thenBy { it.displayName.lowercase() })
            }
            .logFirestoreErrors("users", OperationType.LIST, uid)

    suspend fun updateUserAccess(
        targetUid: String,
        role: UserRole,
        department: String?,
        active: Boolean
    ): Result<Unit> {
        val docPath = "users/$targetUid"
        return try {
            requireUserId()
            val payload = mapOf(
                "role" to role.raw,
                "department" to department?.trim()?.takeIf { it.isNotEmpty() }?.take(80),
                "active" to active,
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.collection("users").document(targetUid).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- 2. Categories ---
    fun observeCategories(uid: String): Flow<List<Category>> =
        db.collection("categories")
            .snapshots()
            .map { snap ->
                snap.toObjects(Category::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareBy<Category> { it.sortOrder }.thenBy { it.department }.thenBy { it.subCategory })
            }
            .logFirestoreErrors("categories", OperationType.LIST, uid)

    suspend fun saveCategory(
        existingId: String?,
        department: String,
        subCategory: String,
        description: String?,
        sortOrder: Long
    ): Result<Unit> {
        val path = if (existingId.isNullOrBlank()) "categories" else "categories/$existingId"
        return try {
            val uid = requireUserId()
            val deptClean = department.trim().take(80)
            val subClean = subCategory.trim().take(100)
            require(deptClean.isNotEmpty() && subClean.isNotEmpty()) {
                "Departemen dan Sub-Kategori wajib diisi."
            }
            if (existingId.isNullOrBlank()) {
                val payload = mapOf(
                    "department" to deptClean,
                    "subCategory" to subClean,
                    "description" to description?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
                    "sortOrder" to sortOrder.coerceIn(0L, 10000L),
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                db.collection("categories").document().set(payload).await()
            } else {
                val payload = mapOf(
                    "department" to deptClean,
                    "subCategory" to subClean,
                    "description" to description?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
                    "sortOrder" to sortOrder.coerceIn(0L, 10000L),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                db.collection("categories").document(existingId).update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCategory(categoryId: String): Result<Unit> {
        val path = "categories/$categoryId"
        return try {
            requireUserId()
            db.collection("categories").document(categoryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- 3. Inventory Items ---
    fun observeItems(uid: String): Flow<List<InventoryItem>> =
        db.collection("items")
            .snapshots()
            .map { snap ->
                snap.toObjects(InventoryItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareBy<InventoryItem> { it.department }.thenBy { it.subCategory }.thenBy { it.name.lowercase() })
            }
            .logFirestoreErrors("items", OperationType.LIST, uid)

    suspend fun saveItem(
        existingId: String?,
        code: String,
        name: String,
        department: String,
        subCategory: String,
        unit: String,
        minStock: Double,
        currentStock: Double,
        unitPrice: Double,
        nearestExpiry: String?,
        notes: String?
    ): Result<Unit> {
        val path = if (existingId.isNullOrBlank()) "items" else "items/$existingId"
        return try {
            val uid = requireUserId()
            val c = code.trim().take(64)
            val n = name.trim().take(120)
            val d = department.trim().take(80)
            val s = subCategory.trim().take(100)
            val u = unit.trim().take(30)
            require(c.isNotEmpty() && n.isNotEmpty() && d.isNotEmpty() && s.isNotEmpty()) {
                "Kode, nama, departemen, dan sub-kategori wajib diisi."
            }
            val safeMin = minStock.coerceAtLeast(0.0)
            val safeStock = currentStock.coerceAtLeast(0.0)
            val safePrice = unitPrice.coerceAtLeast(0.0)
            val expClean = nearestExpiry?.trim()?.takeIf { it.isNotEmpty() }?.take(30)
            val noteClean = notes?.trim()?.takeIf { it.isNotEmpty() }?.take(500)

            if (existingId.isNullOrBlank()) {
                val payload = mapOf(
                    "code" to c,
                    "name" to n,
                    "department" to d,
                    "subCategory" to s,
                    "unit" to u,
                    "minStock" to safeMin,
                    "currentStock" to safeStock,
                    "unitPrice" to safePrice,
                    "nearestExpiry" to expClean,
                    "notes" to noteClean,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                db.collection("items").document().set(payload).await()
            } else {
                val payload = mapOf(
                    "code" to c,
                    "name" to n,
                    "department" to d,
                    "subCategory" to s,
                    "unit" to u,
                    "minStock" to safeMin,
                    "currentStock" to safeStock,
                    "unitPrice" to safePrice,
                    "nearestExpiry" to expClean,
                    "notes" to noteClean,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                db.collection("items").document(existingId).update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteItem(itemId: String): Result<Unit> {
        val path = "items/$itemId"
        return try {
            requireUserId()
            db.collection("items").document(itemId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- 4. Stock Requests & Transactional Approval ---
    fun observeRequests(uid: String, role: UserRole): Flow<List<StockRequest>> {
        val query = if (role == UserRole.STAF_DEPARTEMEN) {
            // Mandatory query alignment with firestore.rules `allow list`
            db.collection("requests").whereEqualTo("requesterId", uid)
        } else {
            db.collection("requests")
        }
        return query.snapshots()
            .map { snap ->
                snap.toObjects(StockRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logFirestoreErrors("requests", OperationType.LIST, uid)
    }

    suspend fun createStockRequest(
        flowType: String,
        targetBranch: String?,
        department: String,
        requesterName: String,
        deliveryMethod: String,
        requesterNote: String?,
        items: List<StockRequestItem>
    ): Result<String> {
        val path = "requests"
        return try {
            val uid = requireUserId()
            require(items.isNotEmpty()) { "Pilih minimal 1 barang untuk diminta." }
            val reqNumber = generateDocNumber("REQ")
            val totalEst = items.sumOf { it.requestedQty * it.unitPrice }
            val payload = mapOf(
                "requestNumber" to reqNumber,
                "flowType" to flowType,
                "targetBranch" to targetBranch?.trim()?.takeIf { it.isNotEmpty() }?.take(100),
                "department" to department.trim().take(80),
                "requesterId" to uid,
                "requesterName" to requesterName.trim().take(100).ifEmpty { "Staf" },
                "status" to "Menunggu Approval",
                "deliveryMethod" to deliveryMethod,
                "requesterNote" to requesterNote?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
                "totalEstimatedCost" to totalEst,
                "totalApprovedCost" to 0.0,
                "items" to items.take(50).map { it.toMap() },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.collection("requests").document().set(payload).await()
            Result.success(reqNumber)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun processRequestApproval(
        request: StockRequest,
        newStatus: String,
        deliveryMethod: String,
        scheduleDateTime: String?,
        headNote: String?,
        updatedItems: List<StockRequestItem>,
        actorName: String
    ): Result<Unit> {
        val path = "requests/${request.id}"
        return try {
            val uid = requireUserId()
            require(request.id.isNotBlank()) { "ID permintaan tidak valid." }

            val totalApproved = updatedItems.sumOf { it.approvedQty.coerceAtLeast(0.0) * it.unitPrice }

            if (newStatus == "Selesai") {
                // Firestore Transaction: Atomically deduct master stock & log audit trail
                db.runTransaction { tx ->
                    val reqRef = db.collection("requests").document(request.id)
                    val reqSnap = tx.get(reqRef)
                    val currentStatus = reqSnap.getString("status") ?: ""
                    if (currentStatus == "Selesai") {
                        throw IllegalStateException("Permintaan ini sudah pernah diselesaikan.")
                    }

                    // PHASE 1: Read all target item documents BEFORE any writes
                    val itemsToDeduct = updatedItems.filter { it.approvedQty > 0.0 && it.itemId.isNotBlank() }
                    val itemSnapshots = itemsToDeduct.associateWith { line ->
                        tx.get(db.collection("items").document(line.itemId))
                    }

                    // PHASE 2: Validate stock availability and compute new values
                    val pendingUpdates = itemsToDeduct.map { line ->
                        val snap = itemSnapshots[line]
                            ?: throw IllegalStateException("Barang ${line.itemName} tidak ditemukan.")
                        if (!snap.exists()) {
                            throw IllegalStateException("Barang ${line.itemName} sudah dihapus dari master stok.")
                        }
                        val beforeStock = snap.getDouble("currentStock") ?: 0.0
                        val afterStock = beforeStock - line.approvedQty
                        if (afterStock < 0.0) {
                            throw IllegalStateException(
                                "Stok ${line.itemName} tidak mencukupi (tersedia ${beforeStock.toInt()} ${line.unit})."
                            )
                        }
                        Triple(line, beforeStock, afterStock)
                    }

                    // PHASE 3: Perform all writes atomically
                    pendingUpdates.forEach { (line, beforeStock, afterStock) ->
                        val itemRef = db.collection("items").document(line.itemId)
                        tx.update(
                            itemRef,
                            mapOf(
                                "currentStock" to afterStock,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        val movRef = db.collection("stock_movements").document()
                        tx.set(
                            movRef,
                            mapOf(
                                "itemId" to line.itemId,
                                "itemCode" to line.itemCode,
                                "itemName" to line.itemName,
                                "department" to line.department,
                                "subCategory" to line.subCategory,
                                "movementType" to "KELUAR_PERMINTAAN",
                                "qtyChange" to -line.approvedQty,
                                "stockBefore" to beforeStock,
                                "stockAfter" to afterStock,
                                "unitPrice" to line.unitPrice,
                                "totalValue" to (line.approvedQty * line.unitPrice),
                                "referenceNo" to request.requestNumber,
                                "flowType" to request.flowType,
                                "note" to headNote?.trim()?.takeIf { it.isNotEmpty() }?.take(400),
                                "actorId" to uid,
                                "actorName" to actorName.take(100),
                                "createdAt" to FieldValue.serverTimestamp()
                            ).filterValues { it != null }
                        )
                    }

                    val reqUpdate = mapOf(
                        "status" to "Selesai",
                        "deliveryMethod" to deliveryMethod,
                        "scheduleDateTime" to scheduleDateTime?.trim()?.takeIf { it.isNotEmpty() }?.take(60),
                        "headNote" to headNote?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
                        "totalApprovedCost" to totalApproved,
                        "items" to updatedItems.map { it.toMap() },
                        "approvedBy" to uid,
                        "completedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                    tx.update(reqRef, reqUpdate)
                }.await()
            } else {
                val reqUpdate = mapOf(
                    "status" to newStatus,
                    "deliveryMethod" to deliveryMethod,
                    "scheduleDateTime" to scheduleDateTime?.trim()?.takeIf { it.isNotEmpty() }?.take(60),
                    "headNote" to headNote?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
                    "totalApprovedCost" to totalApproved,
                    "items" to updatedItems.map { it.toMap() },
                    "approvedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                db.collection("requests").document(request.id).update(reqUpdate).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- 5. Goods Receiving (Barang Masuk) ---
    fun observeReceivings(uid: String): Flow<List<GoodsReceiving>> =
        db.collection("receivings")
            .snapshots()
            .map { snap ->
                snap.toObjects(GoodsReceiving::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logFirestoreErrors("receivings", OperationType.LIST, uid)

    suspend fun recordGoodsReceiving(
        receiveDate: String,
        supplierName: String,
        deliveryNoteNo: String,
        item: InventoryItem,
        qtyIn: Double,
        purchaseUnitPrice: Double,
        canEditPrice: Boolean,
        expiryDate: String?,
        notes: String?,
        actorName: String
    ): Result<Unit> {
        val path = "receivings"
        return try {
            val uid = requireUserId()
            require(supplierName.isNotBlank() && deliveryNoteNo.isNotBlank()) {
                "Nama supplier dan No. Surat Jalan wajib diisi."
            }
            require(qtyIn > 0.0) { "Jumlah barang masuk harus lebih dari 0." }
            val effectivePrice = if (canEditPrice) purchaseUnitPrice.coerceAtLeast(0.0) else item.unitPrice
            val expClean = expiryDate?.trim()?.takeIf { it.isNotEmpty() }?.take(30)
            val noteClean = notes?.trim()?.takeIf { it.isNotEmpty() }?.take(500)

            db.runTransaction { tx ->
                val itemRef = db.collection("items").document(item.id)
                val itemSnap = tx.get(itemRef)
                if (!itemSnap.exists()) {
                    throw IllegalStateException("Barang tidak ditemukan di Master Stok.")
                }
                val beforeStock = itemSnap.getDouble("currentStock") ?: 0.0
                val afterStock = beforeStock + qtyIn
                val existingExpiry = itemSnap.getString("nearestExpiry")
                val nextExpiry = when {
                    expClean == null -> existingExpiry
                    existingExpiry.isNullOrBlank() -> expClean
                    expClean < existingExpiry -> expClean
                    else -> existingExpiry
                }

                val itemUpdate = mutableMapOf<String, Any>(
                    "currentStock" to afterStock,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (canEditPrice) {
                    itemUpdate["unitPrice"] = effectivePrice
                }
                if (nextExpiry != null) {
                    itemUpdate["nearestExpiry"] = nextExpiry
                }
                tx.update(itemRef, itemUpdate)

                val recRef = db.collection("receivings").document()
                tx.set(
                    recRef,
                    mapOf(
                        "receiveDate" to receiveDate.ifBlank { todayIsoDate() },
                        "supplierName" to supplierName.trim().take(120),
                        "deliveryNoteNo" to deliveryNoteNo.trim().take(80),
                        "itemId" to item.id,
                        "itemCode" to item.code,
                        "itemName" to item.name,
                        "department" to item.department,
                        "subCategory" to item.subCategory,
                        "unit" to item.unit,
                        "qtyIn" to qtyIn,
                        "purchaseUnitPrice" to effectivePrice,
                        "totalValue" to (qtyIn * effectivePrice),
                        "expiryDate" to expClean,
                        "notes" to noteClean,
                        "receivedBy" to uid,
                        "receivedByName" to actorName.take(100),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                )

                val movRef = db.collection("stock_movements").document()
                tx.set(
                    movRef,
                    mapOf(
                        "itemId" to item.id,
                        "itemCode" to item.code,
                        "itemName" to item.name,
                        "department" to item.department,
                        "subCategory" to item.subCategory,
                        "movementType" to "MASUK_SUPPLIER",
                        "qtyChange" to qtyIn,
                        "stockBefore" to beforeStock,
                        "stockAfter" to afterStock,
                        "unitPrice" to effectivePrice,
                        "totalValue" to (qtyIn * effectivePrice),
                        "referenceNo" to deliveryNoteNo.trim().take(80),
                        "note" to "Supplier: ${supplierName.trim()}".take(400),
                        "actorId" to uid,
                        "actorName" to actorName.take(100),
                        "createdAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- 6. Stock Opname ---
    fun observeOpnames(uid: String): Flow<List<StockOpname>> =
        db.collection("opnames")
            .snapshots()
            .map { snap ->
                snap.toObjects(StockOpname::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logFirestoreErrors("opnames", OperationType.LIST, uid)

    suspend fun createOpnameSession(
        title: String,
        targetType: String,
        targetDepartment: String?,
        items: List<InventoryItem>,
        actorName: String,
        notes: String?
    ): Result<String> {
        val path = "opnames"
        return try {
            val uid = requireUserId()
            val filtered = if (targetType == "Per Departemen" && !targetDepartment.isNullOrBlank()) {
                items.filter { it.department == targetDepartment }
            } else {
                items
            }
            require(filtered.isNotEmpty()) { "Tidak ada barang pada target opname yang dipilih." }
            val sessionNo = generateDocNumber("OPN")
            val opnameLines = filtered.take(200).map { item ->
                OpnameItem(
                    itemId = item.id,
                    itemCode = item.code,
                    itemName = item.name,
                    department = item.department,
                    subCategory = item.subCategory,
                    unit = item.unit,
                    unitPrice = item.unitPrice,
                    systemQty = item.currentStock,
                    actualQty = item.currentStock,
                    varianceQty = 0.0,
                    varianceValue = 0.0,
                    reason = "Sesuai"
                )
            }
            val payload = mapOf(
                "sessionNumber" to sessionNo,
                "title" to title.trim().take(120).ifEmpty { "Stok Opname ${todayIsoDate()}" },
                "targetType" to targetType,
                "targetDepartment" to targetDepartment?.trim()?.takeIf { it.isNotEmpty() }?.take(80),
                "status" to "Berjalan",
                "totalVarianceQty" to 0.0,
                "totalVarianceValue" to 0.0,
                "items" to opnameLines.map { it.toMap() },
                "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
                "createdBy" to uid,
                "createdByName" to actorName.take(100),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            val docRef = db.collection("opnames").document()
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveOpnameDraft(opnameId: String, lines: List<OpnameItem>, notes: String?): Result<Unit> {
        val path = "opnames/$opnameId"
        return try {
            requireUserId()
            val totalVarQty = lines.sumOf { it.varianceQty }
            val totalVarVal = lines.sumOf { it.varianceValue }
            val payload = mapOf(
                "items" to lines.map { it.toMap() },
                "totalVarianceQty" to totalVarQty,
                "totalVarianceValue" to totalVarVal,
                "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.collection("opnames").document(opnameId).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun completeAndAdjustOpname(
        opname: StockOpname,
        lines: List<OpnameItem>,
        notes: String?,
        actorName: String
    ): Result<Unit> {
        val path = "opnames/${opname.id}"
        return try {
            val uid = requireUserId()
            val totalVarQty = lines.sumOf { it.varianceQty }
            val totalVarVal = lines.sumOf { it.varianceValue }
            val changedLines = lines.filter { it.varianceQty != 0.0 && it.itemId.isNotBlank() }

            db.runTransaction { tx ->
                val opnRef = db.collection("opnames").document(opname.id)
                val opnSnap = tx.get(opnRef)
                if (opnSnap.getString("status") == "Selesai") {
                    throw IllegalStateException("Sesi stok opname ini sudah diselesaikan.")
                }

                // Read all changed items first
                val itemSnaps = changedLines.associateWith { line ->
                    tx.get(db.collection("items").document(line.itemId))
                }

                // Perform writes
                changedLines.forEach { line ->
                    val snap = itemSnaps[line] ?: return@forEach
                    if (!snap.exists()) return@forEach
                    val beforeStock = snap.getDouble("currentStock") ?: line.systemQty
                    val afterStock = line.actualQty.coerceAtLeast(0.0)
                    tx.update(
                        db.collection("items").document(line.itemId),
                        mapOf(
                            "currentStock" to afterStock,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.set(
                        db.collection("stock_movements").document(),
                        mapOf(
                            "itemId" to line.itemId,
                            "itemCode" to line.itemCode,
                            "itemName" to line.itemName,
                            "department" to line.department,
                            "subCategory" to line.subCategory,
                            "movementType" to "PENYESUAIAN_OPNAME",
                            "qtyChange" to (afterStock - beforeStock),
                            "stockBefore" to beforeStock,
                            "stockAfter" to afterStock,
                            "unitPrice" to line.unitPrice,
                            "totalValue" to line.varianceValue,
                            "referenceNo" to opname.sessionNumber,
                            "note" to "Alasan: ${line.reason}".take(400),
                            "actorId" to uid,
                            "actorName" to actorName.take(100),
                            "createdAt" to FieldValue.serverTimestamp()
                        ).filterValues { it != null }
                    )
                }

                tx.update(
                    opnRef,
                    mapOf(
                        "status" to "Selesai",
                        "items" to lines.map { it.toMap() },
                        "totalVarianceQty" to totalVarQty,
                        "totalVarianceValue" to totalVarVal,
                        "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
                        "completedBy" to uid,
                        "completedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- 7. Purchase Requests ---
    fun observePurchaseRequests(uid: String): Flow<List<PurchaseRequest>> =
        db.collection("purchase_requests")
            .snapshots()
            .map { snap ->
                snap.toObjects(PurchaseRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logFirestoreErrors("purchase_requests", OperationType.LIST, uid)

    suspend fun createPurchaseRequest(
        itemId: String?,
        itemCode: String,
        itemName: String,
        department: String,
        subCategory: String,
        unit: String,
        orderQty: Double,
        estimatedUnitPrice: Double,
        urgency: String,
        estimatedArrival: String,
        sourceRequestId: String?,
        notes: String?,
        actorName: String
    ): Result<String> {
        val path = "purchase_requests"
        return try {
            val uid = requireUserId()
            require(itemName.isNotBlank() && orderQty > 0.0) { "Nama barang dan jumlah order wajib valid." }
            val prNumber = generateDocNumber("PR")
            val payload = mapOf(
                "prNumber" to prNumber,
                "itemId" to itemId?.takeIf { it.isNotBlank() },
                "itemCode" to itemCode.trim().take(64).ifEmpty { "MANUAL" },
                "itemName" to itemName.trim().take(120),
                "department" to department.trim().take(80),
                "subCategory" to subCategory.trim().take(100),
                "unit" to unit.trim().take(30),
                "orderQty" to orderQty,
                "estimatedUnitPrice" to estimatedUnitPrice.coerceAtLeast(0.0),
                "estimatedTotal" to (orderQty * estimatedUnitPrice.coerceAtLeast(0.0)),
                "urgency" to urgency,
                "estimatedArrival" to estimatedArrival.ifBlank { todayIsoDate() },
                "status" to "Diajukan",
                "sourceRequestId" to sourceRequestId?.takeIf { it.isNotBlank() },
                "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
                "requestedBy" to uid,
                "requestedByName" to actorName.take(100),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.collection("purchase_requests").document().set(payload).await()
            Result.success(prNumber)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePurchaseRequestStatus(prId: String, newStatus: String): Result<Unit> {
        val path = "purchase_requests/$prId"
        return try {
            requireUserId()
            db.collection("purchase_requests").document(prId)
                .update(
                    mapOf(
                        "status" to newStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- 8. Stock Movements (Audit Trail) ---
    fun observeStockMovements(uid: String): Flow<List<StockMovement>> =
        db.collection("stock_movements")
            .snapshots()
            .map { snap ->
                snap.toObjects(StockMovement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logFirestoreErrors("stock_movements", OperationType.LIST, uid)

    // --- 9. Seed Initial Hotel Data ---
    suspend fun seedInitialHotelData(): Result<Pair<Int, Int>> {
        return try {
            val uid = requireUserId()
            val existingCats = db.collection("categories").limit(1).get().await()
            val existingItems = db.collection("items").limit(1).get().await()

            var catCount = 0
            var itemCount = 0
            val batch = db.batch()

            if (existingCats.isEmpty) {
                HotelSeedData.defaultCategories.forEach { cat ->
                    val ref = db.collection("categories").document()
                    batch.set(
                        ref,
                        mapOf(
                            "department" to cat.department,
                            "subCategory" to cat.subCategory,
                            "description" to cat.description,
                            "sortOrder" to cat.sortOrder,
                            "createdBy" to uid,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    catCount++
                }
            }

            if (existingItems.isEmpty) {
                HotelSeedData.defaultItems.forEach { item ->
                    val ref = db.collection("items").document()
                    batch.set(
                        ref,
                        mapOf(
                            "code" to item.code,
                            "name" to item.name,
                            "department" to item.department,
                            "subCategory" to item.subCategory,
                            "unit" to item.unit,
                            "minStock" to item.minStock,
                            "currentStock" to item.currentStock,
                            "unitPrice" to item.unitPrice,
                            "nearestExpiry" to item.nearestExpiry,
                            "createdBy" to uid,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        ).filterValues { it != null }
                    )
                    itemCount++
                }
            }

            if (catCount > 0 || itemCount > 0) {
                batch.commit().await()
            }
            Result.success(catCount to itemCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "categories/items")
            Result.failure(e)
        }
    }
}
