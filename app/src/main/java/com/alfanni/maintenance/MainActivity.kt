package com.alfanni.maintenance

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var db: DatabaseHelper
    private lateinit var content: LinearLayout
    private val backupCode = 41
    private val restoreCode = 42
    private val navy = 0xFF173D58.toInt()
    private val blue = 0xFF1976A5.toInt()
    private val ink = 0xFF183447.toInt()
    private val pale = 0xFFF2F6F9.toInt()

    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); db = DatabaseHelper(this); showHome() }
    private fun base(title: String) {
        val outer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(pale); layoutDirection = View.LAYOUT_DIRECTION_RTL }
        outer.addView(TextView(this).apply { text = "المركز الفني للصيانة\n$title"; textSize = 21f; setTextColor(-1); typeface = Typeface.DEFAULT_BOLD; setPadding(20,22,20,22); setBackgroundColor(navy); gravity = Gravity.RIGHT })
        val scroll = ScrollView(this)
        content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(16,14,16,24) }
        scroll.addView(content); outer.addView(scroll, LinearLayout.LayoutParams(-1,0,1f)); setContentView(outer)
    }
    private fun text(s: String, size: Float = 16f, bold: Boolean = false) {
        content.addView(TextView(this).apply { text=s; textSize=size; setTextColor(ink); if (bold) typeface=Typeface.DEFAULT_BOLD; setPadding(8,10,8,10); gravity=Gravity.RIGHT })
    }
    private fun field(hint: String): EditText {
        val e=EditText(this).apply { this.hint=hint; textSize=16f; isSingleLine=true; setPadding(14,8,14,8); setBackgroundColor(-1) }
        content.addView(e,LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=9 }); return e
    }
    private fun button(label: String, action: () -> Unit) {
        content.addView(Button(this).apply { text=label; textSize=15f; isAllCaps=false; setTextColor(-1); setBackgroundColor(blue); setOnClickListener { action() } },LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=7 })
    }
    private fun section(label: String) { text(label,18f,true) }
    private fun showHome() {
        base("لوحة التحكم")
        section("أهلاً بك")
        text("إدارة الزبائن وأجهزة الصيانة والحسابات من مكان واحد",14f)
        val summary=db.movementSummary()
        val card=TextView(this).apply { text=summary; textSize=15f; setTextColor(ink); setPadding(18,18,18,18); setBackgroundColor(-1); gravity=Gravity.RIGHT }
        content.addView(card,LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=14 })
        button("＋ إضافة زبون جديد") { addCustomer() }
        button("⌕ البحث عن زبون") { showCustomers() }
        button("＋ استلام جهاز للصيانة") { addRepair() }
        button("⌕ البحث في أجهزة الصيانة") { showRepairs() }
        button("تسجيل حركة مالية / مصروف") { addMovement() }
        button("الفواتير وإرسالها عبر واتساب") { showRepairs() }
        button("التقارير اليومية والشهرية") { showReports() }
        button("سجل الحركات المالية") { showMovements() }
        button("نسخ احتياطي للبيانات") { createBackup() }
        button("استعادة نسخة احتياطية") { restoreBackup() }
        text("الإصدار المطوّر 1.1 — البيانات محفوظة محلياً على هذا الهاتف.",12f)
    }
    private fun addCustomer() {
        base("إضافة زبون")
        val n=field("اسم الزبون *"); val p=field("رقم الهاتف"); val a=field("العنوان")
        button("حفظ الزبون") { if(n.text.isBlank()) toast("اكتب اسم الزبون") else { db.addCustomer(n.text.toString(),p.text.toString(),a.text.toString()); toast("تم حفظ الزبون"); showCustomers() } }
        button("رجوع") { showHome() }
    }
    private fun showCustomers() {
        base("بحث وإدارة الزبائن")
        val search=field("اكتب اسم الزبون أو رقم الهاتف للبحث")
        val results=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        content.addView(results)
        fun refresh(q:String) { results.removeAllViews(); val rows=db.customers(q); if(rows.isEmpty()) results.addView(TextView(this).apply { text="لا توجد نتائج"; setTextColor(ink); setPadding(8,14,8,14) }) else rows.forEach { row -> results.addView(TextView(this).apply { text="👤  $row"; textSize=15f; setTextColor(ink); setPadding(12,14,12,14); setBackgroundColor(-1) },LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=6 }) } }
        search.addTextChangedListener(SimpleWatcher { refresh(it) }); refresh("")
        button("إضافة زبون") { addCustomer() }; button("الرئيسية") { showHome() }
    }
    private fun addMovement() {
        base("تسجيل حركة مالية")
        val customer=field("اسم الزبون أو المورد (اختياري)")
        val kinds=arrayOf("دين","سداد","بيع","شراء","مصروف")
        val spinner=Spinner(this).apply { adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,kinds) }; content.addView(spinner)
        val amount=field("المبلغ بالجنيه المصري *"); val note=field("بيان الحركة")
        button("حفظ الحركة") { val v=amount.text.toString().toDoubleOrNull(); if(v==null||v<=0) toast("أدخل مبلغاً صحيحاً") else { db.addMovement(customer.text.toString(),spinner.selectedItem.toString(),v,note.text.toString()); toast("تم حفظ الحركة"); showHome() } }
        button("رجوع") { showHome() }
    }
    private fun addRepair() {
        base("استلام جهاز للصيانة")
        val customer=field("اسم الزبون *"); val phone=field("رقم الهاتف"); val device=field("نوع الجهاز * — شاشة / ريسيفر / غيره")
        val model=field("الموديل"); val fault=field("وصف العطل")
        val statuses=arrayOf("تم الاستلام","تحت الفحص","تحت الصيانة","جاهز للتسليم","تم التسليم")
        val status=Spinner(this).apply { adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,statuses) }; content.addView(status)
        val cost=field("إجمالي تكلفة الصيانة"); val paid=field("المبلغ المدفوع"); val warranty=field("مدة الضمان بالأيام (مثلاً 30)")
        button("حفظ إيصال الصيانة") {
            val c=cost.text.toString().toDoubleOrNull()?:0.0; val p=paid.text.toString().toDoubleOrNull()?:0.0; val w=warranty.text.toString().toIntOrNull()?:0
            if(customer.text.isBlank()||device.text.isBlank()||c<0||p<0||p>c||w<0) toast("راجع الاسم والجهاز والمبالغ والضمان")
            else { db.addRepair(customer.text.toString(),phone.text.toString(),device.text.toString(),model.text.toString(),fault.text.toString(),status.selectedItem.toString(),c,p,w); toast("تم تسجيل الجهاز وحساب المتبقي"); showRepairs() }
        }
        button("رجوع") { showHome() }
    }
    private fun showRepairs() {
        base("البحث في أجهزة الصيانة والفواتير")
        val search=field("ابحث باسم الزبون أو الهاتف أو نوع الجهاز أو الموديل")
        val results=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }; content.addView(results)
        fun refresh(q:String) {
            results.removeAllViews(); val rows=db.repairRecords(q)
            if(rows.isEmpty()) results.addView(TextView(this).apply { text="لا توجد أجهزة مطابقة"; setTextColor(ink); setPadding(8,14,8,14) })
            rows.forEach { r ->
                val card=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(12,10,12,10); setBackgroundColor(-1) }
                card.addView(TextView(this).apply { text="إيصال رقم #${r.id}\nالزبون: ${r.customer} — ${r.phone}\nالجهاز: ${r.device} ${r.model}\nالعطل: ${r.fault}\nالحالة: ${r.status}\nالإجمالي: ${fmt(r.cost)} ج.م | المدفوع: ${fmt(r.paid)} ج.م\nالمتبقي: ${fmt(r.remaining)} ج.م | الضمان: ${r.warrantyDays} يوم\nالتاريخ: ${r.createdAt}"; textSize=14f; setTextColor(ink); gravity=Gravity.RIGHT })
                card.addView(Button(this).apply { text="إرسال الفاتورة عبر واتساب"; isAllCaps=false; setOnClickListener { shareInvoice(r) } })
                results.addView(card,LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=10 })
            }
        }
        search.addTextChangedListener(SimpleWatcher { refresh(it) }); refresh("")
        button("استلام جهاز جديد") { addRepair() }; button("الرئيسية") { showHome() }
    }
    private fun shareInvoice(r: RepairRecord) {
        val message="المركز الفني للصيانة\nإيصال صيانة رقم: #${r.id}\nاسم الزبون: ${r.customer}\nالهاتف: ${r.phone}\nالجهاز: ${r.device} ${r.model}\nالعطل: ${r.fault}\nالحالة: ${r.status}\nإجمالي الصيانة: ${fmt(r.cost)} ج.م\nالمدفوع: ${fmt(r.paid)} ج.م\nالمتبقي: ${fmt(r.remaining)} ج.م\nالضمان: ${r.warrantyDays} يوم\nالتاريخ: ${r.createdAt}\nشكراً لثقتكم بالمركز الفني للصيانة"
        val intent=Intent(Intent.ACTION_SEND).apply { type="text/plain"; putExtra(Intent.EXTRA_TEXT,message); setPackage("com.whatsapp") }
        try { startActivity(intent) } catch (_:Exception) { val chooser=Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type="text/plain"; putExtra(Intent.EXTRA_TEXT,message) },"إرسال الفاتورة"); startActivity(chooser) }
    }
    private fun showReports() {
        base("التقارير المالية")
        section("تقرير اليوم"); text(db.report("يومي"),14f)
        section("تقرير الشهر"); text(db.report("شهري"),14f)
        text("ملاحظة: الربح المعروض تقديري من الحركات المسجلة، ولا يمثل صافي الربح المحاسبي دون إدخال جميع تكاليف قطع الغيار والتشغيل.",12f)
        button("الرئيسية") { showHome() }
    }
    private fun showMovements() {
        base("سجل الحركات المالية")
        val items=db.recentMovements(); if(items.isEmpty()) text("لا توجد حركات مسجلة") else items.forEach { text(it,13f) }
        button("تسجيل حركة") { addMovement() }; button("الرئيسية") { showHome() }
    }
    private fun createBackup() {
        val intent=Intent(Intent.ACTION_CREATE_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type="application/octet-stream"; putExtra(Intent.EXTRA_TITLE,"alfanni-backup.db") }; startActivityForResult(intent,backupCode)
    }
    private fun restoreBackup() {
        AlertDialog.Builder(this).setTitle("استعادة نسخة احتياطية").setMessage("سيتم استبدال قاعدة البيانات الحالية بالنسخة المختارة. أنشئ نسخة حالية أولاً.").setNegativeButton("إلغاء",null).setPositiveButton("اختيار نسخة") { _,_ ->
            val intent=Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type="*/*" }; startActivityForResult(intent,restoreCode)
        }.show()
    }
    @Deprecated("Deprecated API retained for broad compatibility")
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) {
        super.onActivityResult(requestCode,resultCode,data); if(resultCode!=RESULT_OK||data?.data==null)return
        val uri:Uri=data.data!!
        try {
            if(requestCode==backupCode) { val source=getDatabasePath("alfanni.db"); contentResolver.openOutputStream(uri)?.use { out -> FileInputStream(source).use { it.copyTo(out) } }; toast("تم إنشاء النسخة الاحتياطية") }
            else if(requestCode==restoreCode) { db.close(); val target=getDatabasePath("alfanni.db"); contentResolver.openInputStream(uri)?.use { input -> FileOutputStream(target).use { input.copyTo(it) } }; db=DatabaseHelper(this); toast("تمت استعادة النسخة الاحتياطية"); showHome() }
        } catch(e:Exception) { toast("تعذرت العملية: ${e.localizedMessage}") }
    }
    private fun fmt(v:Double)=String.format(Locale("en"),"%.2f",v)
    private fun toast(s:String)=Toast.makeText(this,s,Toast.LENGTH_LONG).show()
    private class SimpleWatcher(val changed:(String)->Unit): android.text.TextWatcher {
        override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int) {}
        override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int) { changed(s?.toString()?:"") }
        override fun afterTextChanged(s:android.text.Editable?) {}
    }
}
