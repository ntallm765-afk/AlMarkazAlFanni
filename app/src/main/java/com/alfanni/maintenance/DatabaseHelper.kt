package com.alfanni.maintenance

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class DatabaseHelper(context: Context) : SQLiteOpenHelper(context, "alfanni.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE customers(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, phone TEXT, address TEXT, balance REAL NOT NULL DEFAULT 0)")
        db.execSQL("CREATE TABLE movements(id INTEGER PRIMARY KEY AUTOINCREMENT, customer_name TEXT, kind TEXT NOT NULL, amount REAL NOT NULL, note TEXT, created_at TEXT DEFAULT CURRENT_TIMESTAMP)")
        db.execSQL("CREATE TABLE repairs(id INTEGER PRIMARY KEY AUTOINCREMENT, customer_name TEXT NOT NULL, phone TEXT, device TEXT NOT NULL, model TEXT, fault TEXT, status TEXT NOT NULL, cost REAL NOT NULL DEFAULT 0, paid REAL NOT NULL DEFAULT 0, warranty_days INTEGER NOT NULL DEFAULT 0, created_at TEXT DEFAULT CURRENT_TIMESTAMP)")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}

    fun addCustomer(name: String, phone: String, address: String) {
        val v = ContentValues().apply { put("name", name); put("phone", phone); put("address", address) }
        writableDatabase.insert("customers", null, v)
    }
    fun customers(): List<String> {
        val out = mutableListOf<String>()
        readableDatabase.rawQuery("SELECT name, phone, balance FROM customers ORDER BY name", null).use { c ->
            while (c.moveToNext()) out.add("${c.getString(0)} | ${c.getString(1) ?: ""} | الرصيد: ${c.getDouble(2)} ج.م")
        }
        return out
    }
    fun addMovement(customer: String, kind: String, amount: Double, note: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val v = ContentValues().apply { put("customer_name", customer); put("kind", kind); put("amount", amount); put("note", note) }
            db.insert("movements", null, v)
            if (customer.isNotBlank() && (kind == "دين" || kind == "سداد")) {
                val delta = if (kind == "دين") amount else -amount
                db.execSQL("UPDATE customers SET balance = MAX(0, balance + ?) WHERE name = ?", arrayOf(delta, customer))
            }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }
    fun addRepair(customer: String, phone: String, device: String, model: String, fault: String, status: String, cost: Double, paid: Double, warranty: Int) {
        val v = ContentValues().apply {
            put("customer_name", customer); put("phone", phone); put("device", device); put("model", model)
            put("fault", fault); put("status", status); put("cost", cost); put("paid", paid); put("warranty_days", warranty)
        }
        writableDatabase.insert("repairs", null, v)
        val due = (cost - paid).coerceAtLeast(0.0)
        if (due > 0) addMovement(customer, "دين", due, "متبقي صيانة $device")
        if (paid > 0) addMovement(customer, "سداد", paid, "مدفوع صيانة $device")
    }
    fun repairs(): List<String> {
        val out = mutableListOf<String>()
        readableDatabase.rawQuery("SELECT customer_name, device, status, cost, paid, warranty_days FROM repairs ORDER BY id DESC", null).use { c ->
            while (c.moveToNext()) out.add("${c.getString(0)} — ${c.getString(1)} — ${c.getString(2)} | المتبقي: ${c.getDouble(3)-c.getDouble(4)} ج.م | ضمان: ${c.getInt(5)} يوم")
        }
        return out
    }
    fun movementSummary(): String {
        var sales = 0.0; var purchases = 0.0; var debts = 0.0; var paid = 0.0
        readableDatabase.rawQuery("SELECT kind, SUM(amount) FROM movements GROUP BY kind", null).use { c ->
            while (c.moveToNext()) when (c.getString(0)) {
                "بيع" -> sales = c.getDouble(1); "شراء" -> purchases = c.getDouble(1)
                "دين" -> debts = c.getDouble(1); "سداد" -> paid = c.getDouble(1)
            }
        }
        var count = 0; var balance = 0.0
        readableDatabase.rawQuery("SELECT COUNT(*), COALESCE(SUM(balance),0) FROM customers", null).use { c ->
            if (c.moveToFirst()) { count = c.getInt(0); balance = c.getDouble(1) }
        }
        return "عدد الزبائن: $count\nإجمالي أرصدة الديون: ${"%.2f".format(balance)} ج.م\nالمبيعات: ${"%.2f".format(sales)} ج.م\nالمشتريات: ${"%.2f".format(purchases)} ج.م\nالديون المسجلة: ${"%.2f".format(debts)} ج.م\nالتحصيلات: ${"%.2f".format(paid)} ج.م\nفرق المبيعات والمشتريات (ليس صافي الربح): ${"%.2f".format(sales-purchases)} ج.م"
    }
    fun recentMovements(): List<String> {
        val out = mutableListOf<String>()
        readableDatabase.rawQuery("SELECT kind, customer_name, amount, note, created_at FROM movements ORDER BY id DESC LIMIT 100", null).use { c ->
            while (c.moveToNext()) out.add("${c.getString(0)} | ${c.getString(1)} | ${c.getDouble(2)} ج.م | ${c.getString(3) ?: ""} | ${c.getString(4)}")
        }
        return out
    }
}
