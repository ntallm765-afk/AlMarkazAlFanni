package com.alfanni.maintenance

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.util.Locale

data class MovementRecord(val id: Long, val customer: String, val kind: String, val amount: Double, val note: String, val createdAt: String)

data class CustomerLedgerRecord(val source: String, val id: Long, val kind: String, val amount: Double, val note: String, val createdAt: String, val repairId: Long = 0)

data class RepairRecord(val id: Long, val customer: String, val phone: String, val device: String, val model: String, val fault: String, val status: String, val cost: Double, val paid: Double, val warrantyDays: Int, val createdAt: String) {
    val remaining: Double get() = (cost - paid).coerceAtLeast(0.0)
}

class DatabaseHelper(context: Context) : SQLiteOpenHelper(context, "alfanni.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE customers(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, phone TEXT, address TEXT, balance REAL NOT NULL DEFAULT 0)")
        db.execSQL("CREATE TABLE movements(id INTEGER PRIMARY KEY AUTOINCREMENT, customer_name TEXT, kind TEXT NOT NULL, amount REAL NOT NULL, note TEXT, created_at TEXT DEFAULT CURRENT_TIMESTAMP)")
        db.execSQL("CREATE TABLE repairs(id INTEGER PRIMARY KEY AUTOINCREMENT, customer_name TEXT NOT NULL, phone TEXT, device TEXT NOT NULL, model TEXT, fault TEXT, status TEXT NOT NULL, cost REAL NOT NULL DEFAULT 0, paid REAL NOT NULL DEFAULT 0, warranty_days INTEGER NOT NULL DEFAULT 0, created_at TEXT DEFAULT CURRENT_TIMESTAMP)")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}

    fun addCustomer(name: String, phone: String, address: String) {
        val v = ContentValues().apply { put("name", name.trim()); put("phone", phone.trim()); put("address", address.trim()) }
        writableDatabase.insert("customers", null, v)
    }
    fun customerNames(): List<String> {
        val out = mutableListOf<String>()
        readableDatabase.rawQuery("SELECT name FROM customers ORDER BY name", null).use { c -> while (c.moveToNext()) out.add(c.getString(0)) }
        return out
    }
    fun ensureCustomer(name: String, phone: String = "") {
        if (name.isBlank()) return
        val exists = readableDatabase.rawQuery("SELECT 1 FROM customers WHERE name=? LIMIT 1", arrayOf(name.trim())).use { it.moveToFirst() }
        if (!exists) addCustomer(name, phone, "")
        else if (phone.isNotBlank()) writableDatabase.execSQL("UPDATE customers SET phone=? WHERE name=? AND (phone IS NULL OR phone='')", arrayOf(phone.trim(), name.trim()))
    }
    fun customers(query: String = ""): List<String> {
        val out = mutableListOf<String>()
        val q = "%${query.trim()}%"
        readableDatabase.rawQuery("SELECT name, phone, balance FROM customers WHERE name LIKE ? OR phone LIKE ? ORDER BY name", arrayOf(q, q)).use { c ->
            while (c.moveToNext()) out.add("${c.getString(0)} | ${c.getString(1) ?: "بدون هاتف"} | الرصيد: ${money(c.getDouble(2))} ج.م")
        }
        return out
    }
    fun addMovement(customer: String, kind: String, amount: Double, note: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val v = ContentValues().apply { put("customer_name", customer.trim()); put("kind", kind); put("amount", amount); put("note", note.trim()) }
            db.insert("movements", null, v)
            if (customer.isNotBlank() && (kind == "دين" || kind == "سداد")) {
                val delta = if (kind == "دين") amount else -amount
                db.execSQL("UPDATE customers SET balance = MAX(0, balance + ?) WHERE name = ?", arrayOf(delta, customer.trim()))
            }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }
    fun addRepair(customer: String, phone: String, device: String, model: String, fault: String, status: String, cost: Double, paid: Double, warranty: Int) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val v = ContentValues().apply {
                put("customer_name", customer.trim()); put("phone", phone.trim()); put("device", device.trim()); put("model", model.trim())
                put("fault", fault.trim()); put("status", status); put("cost", cost); put("paid", paid); put("warranty_days", warranty)
            }
            db.insert("repairs", null, v)
            ensureCustomer(customer, phone)
            if (cost > 0) {
                val m = ContentValues().apply { put("customer_name", customer.trim()); put("kind", "دين"); put("amount", cost); put("note", "قيمة صيانة $device") }
                db.insert("movements", null, m)
                db.execSQL("UPDATE customers SET balance = balance + ? WHERE name = ?", arrayOf(cost, customer.trim()))
            }
            if (paid > 0) {
                val m = ContentValues().apply { put("customer_name", customer.trim()); put("kind", "سداد"); put("amount", paid); put("note", "مدفوع صيانة $device") }
                db.insert("movements", null, m)
                db.execSQL("UPDATE customers SET balance = MAX(0, balance - ?) WHERE name = ?", arrayOf(paid, customer.trim()))
            }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }
    fun updateMovement(id: Long, customer: String, kind: String, amount: Double, note: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val v = ContentValues().apply { put("customer_name", customer.trim()); put("kind", kind); put("amount", amount); put("note", note.trim()) }
            db.update("movements", v, "id=?", arrayOf(id.toString()))
            // Rebuild balances from the complete ledger so editing a receipt cannot double-count it.
            db.execSQL("UPDATE customers SET balance = MAX(0, COALESCE((SELECT SUM(CASE WHEN kind='دين' THEN amount WHEN kind='سداد' THEN -amount ELSE 0 END) FROM movements WHERE customer_name=customers.name),0))")
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }
    fun customerBalance(customer: String): Double {
        readableDatabase.rawQuery("SELECT balance FROM customers WHERE name=? LIMIT 1", arrayOf(customer)).use { c -> return if (c.moveToFirst()) c.getDouble(0) else 0.0 }
    }
    fun customerLedger(customer: String): List<CustomerLedgerRecord> {
        val out = mutableListOf<CustomerLedgerRecord>()
        readableDatabase.rawQuery("SELECT source,id,kind,amount,note,created_at,repair_id FROM (SELECT 'حركة' AS source,id,kind,amount,COALESCE(note,'') AS note,created_at,0 AS repair_id FROM movements WHERE customer_name=? UNION ALL SELECT 'صيانة' AS source,id,'صيانة' AS kind,cost AS amount,('جهاز: '||device||' — '||status) AS note,created_at,id AS repair_id FROM repairs WHERE customer_name=?) ORDER BY created_at DESC,id DESC", arrayOf(customer, customer)).use { c ->
            while (c.moveToNext()) out.add(CustomerLedgerRecord(c.getString(0), c.getLong(1), c.getString(2), c.getDouble(3), c.getString(4) ?: "", c.getString(5) ?: "", c.getLong(6)))
        }
        return out
    }
    fun updateRepairAmounts(id: Long, newCost: Double, newPaid: Double) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val old = readableDatabase.rawQuery("SELECT customer_name,device,cost,paid FROM repairs WHERE id=?", arrayOf(id.toString())).use { c ->
                if (!c.moveToFirst()) null else arrayOf(c.getString(0), c.getString(1), c.getDouble(2).toString(), c.getDouble(3).toString())
            } ?: return
            val customer = old[0] as String; val device = old[1] as String
            val oldCost = (old[2] as String).toDouble(); val oldPaid = (old[3] as String).toDouble()
            val costDelta = newCost - oldCost
            val paidDelta = newPaid - oldPaid
            if (costDelta != 0.0) {
                val kind = if (costDelta > 0) "دين" else "سداد"; val amount = kotlin.math.abs(costDelta)
                val v = ContentValues().apply { put("customer_name", customer); put("kind", kind); put("amount", amount); put("note", "تعديل تكلفة صيانة #$id — $device") }
                db.insert("movements", null, v)
            }
            if (paidDelta != 0.0) {
                val kind = if (paidDelta > 0) "سداد" else "دين"; val amount = kotlin.math.abs(paidDelta)
                val v = ContentValues().apply { put("customer_name", customer); put("kind", kind); put("amount", amount); put("note", "تعديل المدفوع لصيانة #$id — $device") }
                db.insert("movements", null, v)
            }
            val values = ContentValues().apply { put("cost", newCost); put("paid", newPaid) }
            db.update("repairs", values, "id=?", arrayOf(id.toString()))
            db.execSQL("UPDATE customers SET balance = MAX(0, COALESCE((SELECT SUM(CASE WHEN kind='دين' THEN amount WHEN kind='سداد' THEN -amount ELSE 0 END) FROM movements WHERE customer_name=customers.name),0))")
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }
    fun movementRecords(): List<MovementRecord> {
        val out = mutableListOf<MovementRecord>()
        readableDatabase.rawQuery("SELECT id,customer_name,kind,amount,note,created_at FROM movements ORDER BY id DESC LIMIT 300", null).use { c ->
            while (c.moveToNext()) out.add(MovementRecord(c.getLong(0), c.getString(1) ?: "", c.getString(2), c.getDouble(3), c.getString(4) ?: "", c.getString(5) ?: ""))
        }
        return out
    }
    fun updateRepair(id: Long, customer: String, phone: String, device: String, model: String, fault: String, status: String, warranty: Int) {
        val v = ContentValues().apply { put("customer_name", customer.trim()); put("phone", phone.trim()); put("device", device.trim()); put("model", model.trim()); put("fault", fault.trim()); put("status", status); put("warranty_days", warranty) }
        writableDatabase.update("repairs", v, "id=?", arrayOf(id.toString()))
    }
    fun repairRecords(query: String = ""): List<RepairRecord> {
        val out = mutableListOf<RepairRecord>(); val q = "%${query.trim()}%"
        readableDatabase.rawQuery("SELECT id,customer_name,phone,device,model,fault,status,cost,paid,warranty_days,created_at FROM repairs WHERE customer_name LIKE ? OR phone LIKE ? OR device LIKE ? OR model LIKE ? ORDER BY id DESC", arrayOf(q,q,q,q)).use { c ->
            while (c.moveToNext()) out.add(RepairRecord(c.getLong(0), c.getString(1), c.getString(2) ?: "", c.getString(3), c.getString(4) ?: "", c.getString(5) ?: "", c.getString(6), c.getDouble(7), c.getDouble(8), c.getInt(9), c.getString(10) ?: ""))
        }
        return out
    }
    fun repairs(): List<String> = repairRecords().map { "#${it.id} | ${it.customer} — ${it.device} — ${it.status} | المتبقي: ${money(it.remaining)} ج.م | ضمان: ${it.warrantyDays} يوم" }
    fun movementSummary(): String {
        val totals = movementTotals("1=1", emptyArray())
        val count = scalar("SELECT COUNT(*) FROM customers")
        val balance = scalar("SELECT COALESCE(SUM(balance),0) FROM customers")
        return "عدد الزبائن: ${count.toInt()}\nإجمالي أرصدة الديون: ${money(balance)} ج.م\nالمبيعات: ${money(totals["بيع"] ?: 0.0)} ج.م\nالمشتريات: ${money(totals["شراء"] ?: 0.0)} ج.م\nالمصروفات: ${money(totals["مصروف"] ?: 0.0)} ج.م\nالتحصيلات: ${money(totals["سداد"] ?: 0.0)} ج.م\nالفرق التقديري (ليس صافي الربح): ${money((totals["بيع"] ?: 0.0)-(totals["شراء"] ?: 0.0)-(totals["مصروف"] ?: 0.0))} ج.م"
    }
    fun report(period: String): String {
        val clause = if (period == "يومي") "date(created_at,'localtime') = date('now','localtime')" else "strftime('%Y-%m',created_at,'localtime') = strftime('%Y-%m','now','localtime')"
        val totals = movementTotals(clause, emptyArray())
        val sales = totals["بيع"] ?: 0.0; val purchases = totals["شراء"] ?: 0.0; val expenses = totals["مصروف"] ?: 0.0
        val repair = scalar("SELECT COALESCE(SUM(cost),0) FROM repairs WHERE ${if (period == "يومي") "date(created_at,'localtime')=date('now','localtime')" else "strftime('%Y-%m',created_at,'localtime')=strftime('%Y-%m','now','localtime')"}")
        return "$period — الفترة الحالية\nالمبيعات: ${money(sales)} ج.م\nالمشتريات: ${money(purchases)} ج.م\nالمصروفات: ${money(expenses)} ج.م\nإجمالي قيمة أعمال الصيانة: ${money(repair)} ج.م\nالربح التقديري من الحركات: ${money(sales-purchases-expenses)} ج.م\n\nتنبيه: لا يشمل التقدير تكلفة قطع الغيار غير المسجلة أو تفاصيل تكلفة كل خدمة. قيمة أعمال الصيانة ليست بالضرورة مبلغاً محصلاً."
    }
    private fun movementTotals(where: String, args: Array<String>): Map<String, Double> {
        val result = mutableMapOf<String,Double>()
        readableDatabase.rawQuery("SELECT kind,SUM(amount) FROM movements WHERE $where GROUP BY kind", args).use { c -> while (c.moveToNext()) result[c.getString(0)] = c.getDouble(1) }
        return result
    }
    private fun scalar(sql: String): Double { readableDatabase.rawQuery(sql,null).use { c -> return if (c.moveToFirst()) c.getDouble(0) else 0.0 } }
    fun recentMovements(): List<String> {
        val out = mutableListOf<String>()
        readableDatabase.rawQuery("SELECT kind, customer_name, amount, note, created_at FROM movements ORDER BY id DESC LIMIT 100", null).use { c ->
            while (c.moveToNext()) out.add("${c.getString(0)} | ${c.getString(1) ?: "عام"} | ${money(c.getDouble(2))} ج.م | ${c.getString(3) ?: ""} | ${c.getString(4)}")
        }
        return out
    }
    private fun money(value: Double) = String.format(Locale("ar", "EG"), "%.2f", value)
}
