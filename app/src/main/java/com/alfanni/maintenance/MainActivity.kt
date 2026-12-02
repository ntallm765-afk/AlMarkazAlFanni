package com.alfanni.maintenance

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import java.io.FileInputStream
import java.io.FileOutputStream

class MainActivity : Activity() {
    private lateinit var db: DatabaseHelper
    private lateinit var content: LinearLayout
    private val backupCode = 41
    private val restoreCode = 42

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        db = DatabaseHelper(this)
        showHome()
    }
    private fun base(title: String) {
        val outer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(0xFFF4F7F9.toInt()); layoutDirection = View.LAYOUT_DIRECTION_RTL }
        outer.addView(TextView(this).apply {
            text = "المركز الفني للصيانة\n$title"; textSize = 21f; setTextColor(-1)
            setPadding(20, 22, 20, 22); setBackgroundColor(0xFF173D58.toInt()); gravity = Gravity.RIGHT
        })
        val scroll = ScrollView(this)
        content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(16, 14, 16, 24) }
        scroll.addView(content)
        outer.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(outer)
    }
    private fun text(s: String, size: Float = 16f) {
        content.addView(TextView(this).apply { text = s; textSize = size; setTextColor(0xFF183447.toInt()); setPadding(4, 10, 4, 10); gravity = Gravity.RIGHT })
    }
    private fun field(hint: String): EditText {
        val e = EditText(this).apply { this.hint = hint; textSize = 16f; isSingleLine = true; setPadding(12, 8, 12, 8) }
        content.addView(e, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 8 })
        return e
    }
    private fun button(label: String, action: () -> Unit) {
        content.addView(Button(this).apply { text = label; textSize = 15f; isAllCaps = false; setOnClickListener { action() } },
            LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 6 })
    }
    private fun showHome() {
        base("لوحة التحكم")
        text("إدارة الزبائن والصيانة والمبيعات والضمان")
        text(db.movementSummary(), 15f)
        button("إدارة الزبائن") { showCustomers() }
        button("إضافة زبون جديد") { addCustomer() }
        button("تسجيل حركة مالية") { addMovement() }
        button("تسجيل جهاز للصيانة") { addRepair() }
        button("سجل أجهزة الصيانة") { showRepairs() }
        button("سجل الحركات") { showMovements() }
        button("التقارير") { showReports() }
        button("نسخ احتياطي للبيانات") { createBackup() }
        button("استعادة نسخة احتياطية") { restoreBackup() }
        text("الإصدار الأولي 1.0 — البيانات محفوظة محلياً على هذا الهاتف.", 12f)
    }
    private fun addCustomer() {
        base("إضافة زبون")
        val n = field("اسم الزبون *"); val p = field("رقم الهاتف"); val a = field("العنوان")
        button("حفظ الزبون") {
            if (n.text.isBlank()) toast("اكتب اسم الزبون")
            else { db.addCustomer(n.text.toString(), p.text.toString(), a.text.toString()); toast("تم حفظ الزبون"); showCustomers() }
        }
        button("رجوع") { showHome() }
    }
    private fun showCustomers() {
        base("قائمة الزبائن")
        val list = db.customers()
        if (list.isEmpty()) text("لا يوجد زبائن مسجلون حتى الآن") else list.forEach { text(it, 15f) }
        button("إضافة زبون") { addCustomer() }; button("رجوع للرئيسية") { showHome() }
    }
    private fun addMovement() {
        base("تسجيل حركة مالية")
        val customer = field("اسم الزبون أو المورد (اتركه فارغاً للمبيعات العامة)")
        val kinds = arrayOf("دين", "سداد", "بيع", "شراء")
        val spinner = Spinner(this).apply { adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, kinds) }
        content.addView(spinner)
        val amount = field("المبلغ بالجنيه المصري *"); val note = field("بيان الحركة")
        button("حفظ الحركة") {
            val value = amount.text.toString().toDoubleOrNull()
            if (value == null || value <= 0) toast("أدخل مبلغاً صحيحاً")
            else { db.addMovement(customer.text.toString(), spinner.selectedItem.toString(), value, note.text.toString()); toast("تم حفظ الحركة"); showHome() }
        }
        button("رجوع") { showHome() }
    }
    private fun addRepair() {
        base("استلام جهاز للصيانة")
        val customer = field("اسم الزبون *"); val phone = field("رقم الهاتف")
        val device = field("نوع الجهاز * — شاشة / ريسيفر / غيره")
        val model = field("الموديل"); val fault = field("وصف العطل")
        val statuses = arrayOf("تم الاستلام", "تحت الفحص", "تحت الصيانة", "جاهز للتسليم", "تم التسليم")
        val status = Spinner(this).apply { adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, statuses) }
        content.addView(status)
        val cost = field("إجمالي تكلفة الصيانة"); val paid = field("المبلغ المدفوع"); val warranty = field("مدة الضمان بالأيام (مثلاً 30)")
        button("حفظ إيصال الصيانة") {
            val c = cost.text.toString().toDoubleOrNull() ?: 0.0
            val p = paid.text.toString().toDoubleOrNull() ?: 0.0
            val w = warranty.text.toString().toIntOrNull() ?: 0
            if (customer.text.isBlank() || device.text.isBlank() || c < 0 || p < 0 || p > c || w < 0) toast("راجع الاسم والجهاز والمبالغ والضمان")
            else {
                db.addRepair(customer.text.toString(), phone.text.toString(), device.text.toString(), model.text.toString(),
                    fault.text.toString(), status.selectedItem.toString(), c, p, w)
                toast("تم تسجيل الجهاز وحساب المتبقي"); showHome()
            }
        }
        button("رجوع") { showHome() }
    }
    private fun showRepairs() {
        base("سجل أجهزة الصيانة")
        val items = db.repairs()
        if (items.isEmpty()) text("لا توجد أجهزة مسجلة") else items.forEach { text(it, 14f) }
        button("استلام جهاز جديد") { addRepair() }; button("الرئيسية") { showHome() }
    }
    private fun showMovements() {
        base("سجل الحركات")
        val items = db.recentMovements()
        if (items.isEmpty()) text("لا توجد حركات مسجلة") else items.forEach { text(it, 13f) }
        button("تسجيل حركة") { addMovement() }; button("الرئيسية") { showHome() }
    }
    private fun showReports() {
        base("التقارير")
        text(db.movementSummary())
        text("ملاحظة: صافي الربح الحقيقي يحتاج أيضاً إلى تسجيل تكلفة قطع الغيار ومصروفات التشغيل لكل عملية.", 13f)
        button("الرئيسية") { showHome() }
    }
    private fun createBackup() {
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE); type = "application/octet-stream"
            putExtra(Intent.EXTRA_TITLE, "alfanni-backup.db")
        }
        startActivityForResult(intent, backupCode)
    }
    private fun restoreBackup() {
        AlertDialog.Builder(this).setTitle("استعادة نسخة احتياطية")
            .setMessage("سيتم استبدال قاعدة البيانات الحالية بالنسخة المختارة. أنشئ نسخة حالية أولاً.")
            .setNegativeButton("إلغاء", null)
            .setPositiveButton("اختيار نسخة") { _, _ ->
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "*/*" }
                startActivityForResult(intent, restoreCode)
            }.show()
    }
    @Deprecated("Deprecated API retained for broad compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data?.data == null) return
        val uri: Uri = data.data!!
        try {
            if (requestCode == backupCode) {
                val source = getDatabasePath("alfanni.db")
                contentResolver.openOutputStream(uri)?.use { out -> FileInputStream(source).use { it.copyTo(out) } }
                toast("تم إنشاء النسخة الاحتياطية")
            } else if (requestCode == restoreCode) {
                db.close()
                val target = getDatabasePath("alfanni.db")
                contentResolver.openInputStream(uri)?.use { input -> FileOutputStream(target).use { input.copyTo(it) } }
                db = DatabaseHelper(this); toast("تمت استعادة النسخة الاحتياطية"); showHome()
            }
        } catch (e: Exception) { toast("تعذرت العملية: ${e.localizedMessage}") }
    }
    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()
}
