package com.example.data

data class SeedCategory(
    val department: String,
    val subCategory: String,
    val description: String,
    val sortOrder: Long
)

data class SeedItem(
    val code: String,
    val name: String,
    val department: String,
    val subCategory: String,
    val unit: String,
    val minStock: Double,
    val currentStock: Double,
    val unitPrice: Double,
    val nearestExpiry: String? = null
)

object HotelSeedData {
    val defaultCategories: List<SeedCategory> = listOf(
        // Kitchen
        SeedCategory("Kitchen", "Dry Goods & Groceries", "Beras, tepung, minyak, bumbu kering, & bahan pokok", 10),
        SeedCategory("Kitchen", "Fresh & Perishable", "Sayuran segar, daging, unggas, seafood, & produk susu", 11),
        SeedCategory("Kitchen", "Frozen Food", "Bahan beku olahan, kentang goreng, pastry beku", 12),
        SeedCategory("Kitchen", "Kitchen Packaging", "Aluminium foil, cling wrap, box take-away, kantong", 13),
        // Bar
        SeedCategory("Bar", "Spirits & Wine", "Koleksi wine, spirit, & liqueur bar", 20),
        SeedCategory("Bar", "Non-Alcoholic & Mixers", "Air mineral, jus, soda, tonic water", 21),
        SeedCategory("Bar", "Coffee Tea & Syrups", "Biji kopi, teh premium, sirup rasa, gula cair", 22),
        SeedCategory("Bar", "Bar Disposables", "Sedotan kertas, napkin bar, coaster, cup take-away", 23),
        // Housekeeping
        SeedCategory("Housekeeping", "Guest Room Amenities", "Sabun, sampo, sikat gigi, sandal hotel, dental kit", 30),
        SeedCategory("Housekeeping", "Cleaning Chemicals", "Pembersih lantai, kaca, kamar mandi, disinfektan", 31),
        SeedCategory("Housekeeping", "Cleaning Equipment & Paper", "Tisu toilet, tisu wajah, kantong sampah, mop, kain lap", 32),
        SeedCategory("Housekeeping", "Linen & Laundry", "Handuk, seprai, sarung bantal, bath robe, deterjen", 33),
        // Engineering
        SeedCategory("Engineering", "Electrical & Lighting", "Lampu LED, baterai, sakelar, kabel", 40),
        SeedCategory("Engineering", "Plumbing & Sanitary", "Kran air, seal karet, pipa PVC, shower head", 41),
        // General & Admin
        SeedCategory("General & Admin", "Stationery & ATK", "Kertas A4, pulpen, map, buku tamu, toner printer", 50),
        SeedCategory("General & Admin", "Uniform & Safety", "Seragam staf, apron, sarung tangan, masker, P3K", 51)
    )

    val defaultItems: List<SeedItem> = listOf(
        // Kitchen
        SeedItem("KIT-8991001", "Beras Pandan Wangi Premium", "Kitchen", "Dry Goods & Groceries", "Kg", 25.0, 80.0, 16500.0, "2027-08-30"),
        SeedItem("KIT-8991002", "Minyak Goreng Nabati 5L", "Kitchen", "Dry Goods & Groceries", "Liter", 20.0, 45.0, 19500.0, "2027-06-15"),
        SeedItem("KIT-8991003", "Susu UHT Full Cream 1L", "Kitchen", "Fresh & Perishable", "Kotak", 12.0, 8.0, 18500.0, "2027-01-18"),
        SeedItem("KIT-8991004", "Kentang Beku Shoestring 2.5Kg", "Kitchen", "Frozen Food", "Pack", 10.0, 22.0, 74000.0, "2027-05-10"),
        SeedItem("KIT-8991005", "Aluminium Foil Roll 45cm", "Kitchen", "Kitchen Packaging", "Roll", 6.0, 4.0, 68000.0),
        // Bar
        SeedItem("BAR-8992001", "House Red Wine Cabernet 750ml", "Bar", "Spirits & Wine", "Botol", 6.0, 18.0, 285000.0),
        SeedItem("BAR-8992002", "Sparkling Mineral Water 330ml", "Bar", "Non-Alcoholic & Mixers", "Dus", 8.0, 14.0, 145000.0, "2027-09-20"),
        SeedItem("BAR-8992003", "Biji Kopi Arabika House Blend", "Bar", "Coffee Tea & Syrups", "Kg", 5.0, 12.0, 215000.0, "2027-04-12"),
        SeedItem("BAR-8992004", "Sirup Vanilla Monin 700ml", "Bar", "Coffee Tea & Syrups", "Botol", 4.0, 0.0, 165000.0, "2027-02-01"),
        SeedItem("BAR-8992005", "Sedotan Kertas Hitam (250pcs)", "Bar", "Bar Disposables", "Pack", 10.0, 24.0, 32000.0),
        // Housekeeping
        SeedItem("HKG-8993001", "Shampoo Botol Hotel 30ml", "Housekeeping", "Guest Room Amenities", "Botol", 100.0, 360.0, 4200.0, "2028-01-10"),
        SeedItem("HKG-8993002", "Dental Kit Tamu (Sikat+Pasta)", "Housekeeping", "Guest Room Amenities", "Set", 100.0, 75.0, 3800.0),
        SeedItem("HKG-8993003", "Cairan Pembersih Kaca 4L", "Housekeeping", "Cleaning Chemicals", "Liter", 8.0, 20.0, 24000.0, "2027-11-30"),
        SeedItem("HKG-8993004", "Tisu Toilet Roll Jumbo", "Housekeeping", "Cleaning Equipment & Paper", "Dus", 6.0, 16.0, 198000.0),
        SeedItem("HKG-8993005", "Handuk Mandi Putih 70x140", "Housekeeping", "Linen & Laundry", "Pcs", 40.0, 120.0, 88000.0),
        // Engineering
        SeedItem("ENG-8994001", "Lampu LED Bulb 9W Warm White", "Engineering", "Electrical & Lighting", "Pcs", 15.0, 38.0, 29000.0),
        SeedItem("ENG-8994002", "Shower Head Chromed Anti-Limescale", "Engineering", "Plumbing & Sanitary", "Pcs", 4.0, 6.0, 145000.0),
        // General & Admin
        SeedItem("ADM-8995001", "Kertas HVS A4 80gsm", "General & Admin", "Stationery & ATK", "Box", 4.0, 9.0, 235000.0),
        SeedItem("ADM-8995002", "Sarung Tangan Nitrile Disposable", "General & Admin", "Uniform & Safety", "Box", 5.0, 3.0, 78000.0)
    )
}
