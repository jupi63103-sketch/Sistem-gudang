package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.HotelRepository
import com.example.data.friendlyFirestoreMessage
import com.example.model.Category
import com.example.model.GoodsReceiving
import com.example.model.InventoryItem
import com.example.model.OpnameItem
import com.example.model.PurchaseRequest
import com.example.model.StockMovement
import com.example.model.StockOpname
import com.example.model.StockRequest
import com.example.model.StockRequestItem
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.UserRole
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface AppBannerMessage {
    data class Success(val text: String) : AppBannerMessage
    data class Error(val text: String) : AppBannerMessage
}

@OptIn(ExperimentalCoroutinesApi::class)
class LogiHotelViewModel(
    private val repository: HotelRepository,
    private val currentUser: FirebaseUser
) : ViewModel() {

    val userId: String = currentUser.uid

    private val _busy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _messages = MutableSharedFlow<AppBannerMessage>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    private val _profileReady = MutableStateFlow(false)

    private fun <T> Flow<T>.toSafeUiState(): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                emit(UiState.Error(friendlyFirestoreMessage(fsError ?: error)))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    init {
        viewModelScope.launch {
            val res = repository.ensureUserProfile(currentUser)
            _profileReady.value = true
            res.onFailure { err ->
                _messages.tryEmit(AppBannerMessage.Error(friendlyFirestoreMessage(err)))
            }
        }
    }

    val profileState: StateFlow<UiState<UserProfile?>> = _profileReady
        .flatMapLatest { ready ->
            if (!ready) flowOf(null) else repository.observeMyProfile(userId)
        }
        .toSafeUiState()

    private val activeRoleFlow: Flow<UserRole> = profileState
        .map { state ->
            when (state) {
                is UiState.Success -> {
                    val p = state.data
                    if (p != null && p.active) p.userRole else UserRole.MENUNGGU_VERIFIKASI
                }
                else -> UserRole.MENUNGGU_VERIFIKASI
            }
        }
        .distinctUntilChanged()

    val categoriesState: StateFlow<UiState<List<Category>>> = activeRoleFlow
        .flatMapLatest { role ->
            if (role == UserRole.MENUNGGU_VERIFIKASI) flowOf(emptyList())
            else repository.observeCategories(userId)
        }
        .toSafeUiState()

    val itemsState: StateFlow<UiState<List<InventoryItem>>> = activeRoleFlow
        .flatMapLatest { role ->
            if (role == UserRole.MENUNGGU_VERIFIKASI) flowOf(emptyList())
            else repository.observeItems(userId)
        }
        .toSafeUiState()

    val requestsState: StateFlow<UiState<List<StockRequest>>> = activeRoleFlow
        .flatMapLatest { role ->
            if (role == UserRole.MENUNGGU_VERIFIKASI) flowOf(emptyList())
            else repository.observeRequests(userId, role)
        }
        .toSafeUiState()

    val receivingsState: StateFlow<UiState<List<GoodsReceiving>>> = activeRoleFlow
        .flatMapLatest { role ->
            if (role == UserRole.KEPALA_GUDANG || role == UserRole.STAF_GUDANG || role == UserRole.FINANCE) {
                repository.observeReceivings(userId)
            } else flowOf(emptyList())
        }
        .toSafeUiState()

    val opnamesState: StateFlow<UiState<List<StockOpname>>> = activeRoleFlow
        .flatMapLatest { role ->
            if (role == UserRole.KEPALA_GUDANG || role == UserRole.STAF_GUDANG || role == UserRole.FINANCE) {
                repository.observeOpnames(userId)
            } else flowOf(emptyList())
        }
        .toSafeUiState()

    val purchaseRequestsState: StateFlow<UiState<List<PurchaseRequest>>> = activeRoleFlow
        .flatMapLatest { role ->
            if (role == UserRole.KEPALA_GUDANG || role == UserRole.STAF_GUDANG || role == UserRole.FINANCE) {
                repository.observePurchaseRequests(userId)
            } else flowOf(emptyList())
        }
        .toSafeUiState()

    val movementsState: StateFlow<UiState<List<StockMovement>>> = activeRoleFlow
        .flatMapLatest { role ->
            if (role == UserRole.KEPALA_GUDANG || role == UserRole.STAF_GUDANG || role == UserRole.FINANCE) {
                repository.observeStockMovements(userId)
            } else flowOf(emptyList())
        }
        .toSafeUiState()

    val allUsersState: StateFlow<UiState<List<UserProfile>>> = activeRoleFlow
        .flatMapLatest { role ->
            if (role == UserRole.KEPALA_GUDANG) repository.observeAllUsers(userId)
            else flowOf(emptyList())
        }
        .toSafeUiState()

    private fun currentActorName(): String {
        val prof = (profileState.value as? UiState.Success)?.data
        return prof?.displayName?.takeIf { it.isNotBlank() }
            ?: currentUser.displayName?.takeIf { it.isNotBlank() }
            ?: currentUser.email?.substringBefore("@")
            ?: "Staf"
    }

    fun refreshProfile() {
        viewModelScope.launch {
            _busy.value = true
            repository.ensureUserProfile(currentUser)
                .onFailure { _messages.tryEmit(AppBannerMessage.Error(friendlyFirestoreMessage(it))) }
            _busy.value = false
        }
    }

    // --- Actions ---
    private fun runAction(successMsg: String, block: suspend () -> Result<*>, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _busy.value = true
            val res = block()
            _busy.value = false
            res.onSuccess {
                _messages.tryEmit(AppBannerMessage.Success(successMsg))
                onSuccess()
            }.onFailure { err ->
                _messages.tryEmit(AppBannerMessage.Error(friendlyFirestoreMessage(err)))
            }
        }
    }

    fun seedInitialHotelData() {
        viewModelScope.launch {
            _busy.value = true
            val res = repository.seedInitialHotelData()
            _busy.value = false
            res.onSuccess { (cats, items) ->
                if (cats == 0 && items == 0) {
                    _messages.tryEmit(AppBannerMessage.Success("Database sudah berisi kategori dan barang awal."))
                } else {
                    _messages.tryEmit(
                        AppBannerMessage.Success("Berhasil menambahkan $cats kategori dan $items barang contoh hotel.")
                    )
                }
            }.onFailure { err ->
                _messages.tryEmit(AppBannerMessage.Error(friendlyFirestoreMessage(err)))
            }
        }
    }

    fun updateUserAccess(targetUid: String, role: UserRole, department: String?, active: Boolean) =
        runAction(
            successMsg = "Hak akses staf berhasil diperbarui.",
            block = { repository.updateUserAccess(targetUid, role, department, active) }
        )

    fun saveCategory(
        existingId: String?,
        department: String,
        subCategory: String,
        description: String?,
        sortOrder: Long,
        onDone: () -> Unit
    ) = runAction(
        successMsg = if (existingId == null) "Kategori baru ditambahkan." else "Kategori diperbarui.",
        block = { repository.saveCategory(existingId, department, subCategory, description, sortOrder) },
        onSuccess = onDone
    )

    fun deleteCategory(categoryId: String) = runAction(
        successMsg = "Kategori dihapus.",
        block = { repository.deleteCategory(categoryId) }
    )

    fun saveItem(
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
        notes: String?,
        onDone: () -> Unit
    ) = runAction(
        successMsg = if (existingId == null) "Barang baru tersimpan ke Master Stok." else "Data barang diperbarui.",
        block = {
            repository.saveItem(
                existingId, code, name, department, subCategory,
                unit, minStock, currentStock, unitPrice, nearestExpiry, notes
            )
        },
        onSuccess = onDone
    )

    fun deleteItem(itemId: String) = runAction(
        successMsg = "Barang dihapus dari Master Stok.",
        block = { repository.deleteItem(itemId) }
    )

    fun createStockRequest(
        flowType: String,
        targetBranch: String?,
        department: String,
        deliveryMethod: String,
        requesterNote: String?,
        items: List<StockRequestItem>,
        onDone: () -> Unit
    ) = runAction(
        successMsg = "Permintaan barang berhasil diajukan.",
        block = {
            repository.createStockRequest(
                flowType, targetBranch, department, currentActorName(),
                deliveryMethod, requesterNote, items
            )
        },
        onSuccess = onDone
    )

    fun processRequestApproval(
        request: StockRequest,
        newStatus: String,
        deliveryMethod: String,
        scheduleDateTime: String?,
        headNote: String?,
        updatedItems: List<StockRequestItem>,
        onDone: () -> Unit
    ) = runAction(
        successMsg = if (newStatus == "Selesai") {
            "Permintaan selesai & stok gudang otomatis berkurang."
        } else {
            "Status permintaan diperbarui ke $newStatus."
        },
        block = {
            repository.processRequestApproval(
                request, newStatus, deliveryMethod, scheduleDateTime, headNote,
                updatedItems, currentActorName()
            )
        },
        onSuccess = onDone
    )

    fun recordGoodsReceiving(
        receiveDate: String,
        supplierName: String,
        deliveryNoteNo: String,
        item: InventoryItem,
        qtyIn: Double,
        purchaseUnitPrice: Double,
        canEditPrice: Boolean,
        expiryDate: String?,
        notes: String?,
        onDone: () -> Unit
    ) = runAction(
        successMsg = "Barang masuk tercatat & stok otomatis bertambah.",
        block = {
            repository.recordGoodsReceiving(
                receiveDate, supplierName, deliveryNoteNo, item, qtyIn,
                purchaseUnitPrice, canEditPrice, expiryDate, notes, currentActorName()
            )
        },
        onSuccess = onDone
    )

    fun createOpnameSession(
        title: String,
        targetType: String,
        targetDepartment: String?,
        items: List<InventoryItem>,
        notes: String?,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = repository.createOpnameSession(
                title, targetType, targetDepartment, items, currentActorName(), notes
            )
            _busy.value = false
            res.onSuccess { newId ->
                _messages.tryEmit(AppBannerMessage.Success("Sesi stok opname baru dibuat."))
                onCreated(newId)
            }.onFailure { err ->
                _messages.tryEmit(AppBannerMessage.Error(friendlyFirestoreMessage(err)))
            }
        }
    }

    fun saveOpnameDraft(opnameId: String, lines: List<OpnameItem>, notes: String?) = runAction(
        successMsg = "Progres hitung fisik disimpan.",
        block = { repository.saveOpnameDraft(opnameId, lines, notes) }
    )

    fun completeOpname(
        opname: StockOpname,
        lines: List<OpnameItem>,
        notes: String?,
        onDone: () -> Unit
    ) = runAction(
        successMsg = "Stok opname selesai & stok sistem telah disesuaikan.",
        block = { repository.completeAndAdjustOpname(opname, lines, notes, currentActorName()) },
        onSuccess = onDone
    )

    fun createPurchaseRequest(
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
        onDone: () -> Unit = {}
    ) = runAction(
        successMsg = "Purchase Request berhasil diajukan.",
        block = {
            repository.createPurchaseRequest(
                itemId, itemCode, itemName, department, subCategory, unit,
                orderQty, estimatedUnitPrice, urgency, estimatedArrival,
                sourceRequestId, notes, currentActorName()
            )
        },
        onSuccess = onDone
    )

    fun updatePurchaseRequestStatus(prId: String, newStatus: String) = runAction(
        successMsg = "Status Purchase Request diubah ke $newStatus.",
        block = { repository.updatePurchaseRequestStatus(prId, newStatus) }
    )
}
