package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class UserRole(val raw: String, val labelId: String, val shortDesc: String) {
    MENUNGGU_VERIFIKASI(
        "MENUNGGU_VERIFIKASI",
        "Menunggu Verifikasi",
        "Menunggu aktivasi dan penetapan peran oleh Kepala Gudang"
    ),
    KEPALA_GUDANG(
        "KEPALA_GUDANG",
        "Kepala Gudang",
        "Akses penuh ke semua modul, approval, harga, laporan, & kelola pengguna"
    ),
    STAF_DEPARTEMEN(
        "STAF_DEPARTEMEN",
        "Staf Departemen",
        "Melihat stok tersedia, membuat permintaan barang, & pantau jadwal"
    ),
    STAF_GUDANG(
        "STAF_GUDANG",
        "Staf Gudang",
        "Input barang masuk dan hitung fisik stok opname (tanpa ubah harga/approval)"
    ),
    FINANCE(
        "FINANCE",
        "Finance / Accounting",
        "Akses baca & unduh laporan biaya departemen, nilai aset, & selisih opname"
    );

    companion object {
        fun fromRaw(value: String?): UserRole =
            entries.firstOrNull { it.raw == value || it.name == value } ?: MENUNGGU_VERIFIKASI
    }
}

object HotelConstants {
    const val BOOTSTRAPPED_ADMIN_EMAIL = "restuakbarullah8@gmail.com"

    val UNITS = listOf("Pcs", "Botol", "Dus", "Kg", "Gram", "Liter", "Ml", "Pack", "Box", "Roll", "Set")

    val FLOW_TYPES = listOf(
        "Permintaan Kitchen",
        "Permintaan Bar",
        "Amenities Harian Housekeeping",
        "Transfer Cabang Lain"
    )

    val REQUEST_STATUSES = listOf(
        "Menunggu Approval",
        "Disetujui Penuh",
        "Disetujui Sebagian",
        "Pending Restock",
        "Siap Diambil/Dikirim",
        "Selesai",
        "Ditolak"
    )

    val DELIVERY_METHODS = listOf(
        "Ambil di Gudang",
        "Kirim ke Cabang"
    )

    val VARIANCE_REASONS = listOf(
        "Sesuai",
        "Rusak",
        "Expired",
        "Hilang",
        "Salah Input"
    )

    val PR_URGENCIES = listOf("Urgent", "Reguler")

    val PR_STATUSES = listOf("Diajukan", "PO Terbit", "Sudah Diterima")

    val DEPARTMENTS_DEFAULT = listOf(
        "Kitchen",
        "Bar",
        "Housekeeping",
        "Engineering",
        "General & Admin",
        "Cabang Lain",
        "Gudang",
        "Finance"
    )
}

enum class StockHealth(val label: String) {
    SAFE("Aman"),
    LOW("Menipis"),
    EMPTY("Kosong")
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val role: String = UserRole.MENUNGGU_VERIFIKASI.raw,
    val department: String? = null,
    val active: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val userRole: UserRole get() = UserRole.fromRaw(role)
}

@Keep
@IgnoreExtraProperties
data class Category(
    @DocumentId val id: String = "",
    val department: String = "",
    val subCategory: String = "",
    val description: String? = null,
    val sortOrder: Long = 0L,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class InventoryItem(
    @DocumentId val id: String = "",
    val code: String = "",
    val name: String = "",
    val department: String = "",
    val subCategory: String = "",
    val unit: String = "Pcs",
    val minStock: Double = 0.0,
    val currentStock: Double = 0.0,
    val unitPrice: Double = 0.0,
    val nearestExpiry: String? = null,
    val notes: String? = null,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val totalValue: Double get() = currentStock * unitPrice

    val stockHealth: StockHealth
        get() = when {
            currentStock <= 0.0 -> StockHealth.EMPTY
            currentStock <= minStock -> StockHealth.LOW
            else -> StockHealth.SAFE
        }
}

@Keep
@IgnoreExtraProperties
data class StockRequestItem(
    val itemId: String = "",
    val itemCode: String = "",
    val itemName: String = "",
    val department: String = "",
    val subCategory: String = "",
    val unit: String = "Pcs",
    val unitPrice: Double = 0.0,
    val requestedQty: Double = 0.0,
    val approvedQty: Double = 0.0,
    val stockAtRequest: Double = 0.0
) {
    fun toMap(): Map<String, Any> = mapOf(
        "itemId" to itemId,
        "itemCode" to itemCode,
        "itemName" to itemName,
        "department" to department,
        "subCategory" to subCategory,
        "unit" to unit,
        "unitPrice" to unitPrice,
        "requestedQty" to requestedQty,
        "approvedQty" to approvedQty,
        "stockAtRequest" to stockAtRequest
    )
}

@Keep
@IgnoreExtraProperties
data class StockRequest(
    @DocumentId val id: String = "",
    val requestNumber: String = "",
    val flowType: String = "Permintaan Kitchen",
    val targetBranch: String? = null,
    val department: String = "Kitchen",
    val requesterId: String = "",
    val requesterName: String = "",
    val status: String = "Menunggu Approval",
    val deliveryMethod: String = "Ambil di Gudang",
    val scheduleDateTime: String? = null,
    val headNote: String? = null,
    val requesterNote: String? = null,
    val totalEstimatedCost: Double = 0.0,
    val totalApprovedCost: Double = 0.0,
    val items: List<StockRequestItem> = emptyList(),
    val approvedBy: String? = null,
    @ServerTimestamp val completedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GoodsReceiving(
    @DocumentId val id: String = "",
    val receiveDate: String = "",
    val supplierName: String = "",
    val deliveryNoteNo: String = "",
    val itemId: String = "",
    val itemCode: String = "",
    val itemName: String = "",
    val department: String = "",
    val subCategory: String = "",
    val unit: String = "Pcs",
    val qtyIn: Double = 0.0,
    val purchaseUnitPrice: Double = 0.0,
    val totalValue: Double = 0.0,
    val expiryDate: String? = null,
    val notes: String? = null,
    val receivedBy: String = "",
    val receivedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OpnameItem(
    val itemId: String = "",
    val itemCode: String = "",
    val itemName: String = "",
    val department: String = "",
    val subCategory: String = "",
    val unit: String = "Pcs",
    val unitPrice: Double = 0.0,
    val systemQty: Double = 0.0,
    val actualQty: Double = 0.0,
    val varianceQty: Double = 0.0,
    val varianceValue: Double = 0.0,
    val reason: String = "Sesuai"
) {
    fun toMap(): Map<String, Any> = mapOf(
        "itemId" to itemId,
        "itemCode" to itemCode,
        "itemName" to itemName,
        "department" to department,
        "subCategory" to subCategory,
        "unit" to unit,
        "unitPrice" to unitPrice,
        "systemQty" to systemQty,
        "actualQty" to actualQty,
        "varianceQty" to varianceQty,
        "varianceValue" to varianceValue,
        "reason" to reason
    )
}

@Keep
@IgnoreExtraProperties
data class StockOpname(
    @DocumentId val id: String = "",
    val sessionNumber: String = "",
    val title: String = "",
    val targetType: String = "Semua Barang",
    val targetDepartment: String? = null,
    val status: String = "Berjalan",
    val totalVarianceQty: Double = 0.0,
    val totalVarianceValue: Double = 0.0,
    val items: List<OpnameItem> = emptyList(),
    val notes: String? = null,
    val createdBy: String = "",
    val createdByName: String = "",
    val completedBy: String? = null,
    @ServerTimestamp val completedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PurchaseRequest(
    @DocumentId val id: String = "",
    val prNumber: String = "",
    val itemId: String? = null,
    val itemCode: String = "",
    val itemName: String = "",
    val department: String = "",
    val subCategory: String = "",
    val unit: String = "Pcs",
    val orderQty: Double = 0.0,
    val estimatedUnitPrice: Double = 0.0,
    val estimatedTotal: Double = 0.0,
    val urgency: String = "Reguler",
    val estimatedArrival: String = "",
    val status: String = "Diajukan",
    val sourceRequestId: String? = null,
    val notes: String? = null,
    val requestedBy: String = "",
    val requestedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StockMovement(
    @DocumentId val id: String = "",
    val itemId: String = "",
    val itemCode: String = "",
    val itemName: String = "",
    val department: String = "",
    val subCategory: String = "",
    val movementType: String = "",
    val qtyChange: Double = 0.0,
    val stockBefore: Double = 0.0,
    val stockAfter: Double = 0.0,
    val unitPrice: Double = 0.0,
    val totalValue: Double = 0.0,
    val referenceNo: String = "",
    val flowType: String? = null,
    val note: String? = null,
    val actorId: String = "",
    val actorName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)
