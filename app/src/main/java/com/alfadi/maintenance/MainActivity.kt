package com.alfadi.maintenance

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Typeface
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Color
import android.graphics.RectF
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit
import java.io.File
import android.graphics.drawable.GradientDrawable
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
    private val driveFolderCode = 43
    private val navy = 0xFF173D58.toInt()
    private val blue = 0xFF1976A5.toInt()
    private val ink = 0xFF183447.toInt()
    private val pale = 0xFFF2F6F9.toInt()
    private var tileRow: LinearLayout? = null
    private var tileCount = 0

    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); db = DatabaseHelper(this); showHome() }
    private fun base(title: String) {
        val outer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(pale); layoutDirection = View.LAYOUT_DIRECTION_RTL }
        outer.addView(TextView(this).apply { text = "الفادي للصيانة  •  $title"; textSize = 20f; setTextColor(-1); typeface = Typeface.DEFAULT_BOLD; setPadding(20,22,20,22); setBackgroundColor(navy); gravity = Gravity.RIGHT })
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
    private fun customerField(hint: String): AutoCompleteTextView {
        val e = AutoCompleteTextView(this).apply {
            this.hint = hint; textSize = 16f; threshold = 1; setPadding(14, 8, 14, 8)
            setBackgroundColor(-1)
            setAdapter(ArrayAdapter(this@MainActivity, android.R.layout.simple_dropdown_item_1line, db.customerNames()))
        }
        content.addView(e, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 9 })
        return e
    }
    private fun button(label: String, action: () -> Unit) {
        content.addView(Button(this).apply { text=label; textSize=15f; isAllCaps=false; setTextColor(-1); setBackgroundColor(blue); setOnClickListener { action() } },LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=7 })
    }
    private fun section(label: String) { text(label,18f,true) }
    private fun showHome() {
        tileRow = null; tileCount = 0
        base("الرئيسية")
        // Brand header inspired by the approved blue technology dashboard.
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(18, 22, 18, 22)
            background = roundedBackground(0xFF073B86.toInt(), 0xFF0878D1.toInt(), 24)
        }
        hero.addView(TextView(this).apply {
            text = "⚙️  الفادي للصيانة"
            textSize = 25f; typeface = Typeface.DEFAULT_BOLD; setTextColor(-1)
            gravity = Gravity.CENTER
        })
        hero.addView(TextView(this).apply {
            text = "صيانة الشاشات والريسيفر والأجهزة الإلكترونية"
            textSize = 14f; setTextColor(-1); gravity = Gravity.CENTER
            setPadding(4, 8, 4, 8)
        })
        val promise = TextView(this).apply {
            text = "صيانة فورية  •  قطع غيار أصلية  •  بالضمان"
            textSize = 15f; typeface = Typeface.DEFAULT_BOLD
            setTextColor(0xFF173047.toInt()); gravity = Gravity.CENTER
            setPadding(12, 9, 12, 9)
            background = roundedBackground(0xFFFFC928.toInt(), 0xFFFFE27A.toInt(), 30)
        }
        hero.addView(promise)
        content.addView(hero, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 12 })

        val search = EditText(this).apply {
            hint = "⌕  بحث سريع عن الزبائن أو الأجهزة..."
            textSize = 16f; setSingleLine(true); gravity = Gravity.RIGHT or Gravity.CENTER_VERTICAL
            setPadding(16, 10, 16, 10); setTextColor(ink)
            background = roundedBackground(-1, -1, 28)
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
        }
        content.addView(search, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 14 })
        search.setOnEditorActionListener { _, _, _ ->
            val q = search.text.toString().trim()
            if (q.isNotEmpty()) showSearchResults(q) else toast("اكتب اسم الزبون أو الجهاز للبحث")
            true
        }
        search.setOnClickListener { if (search.text.isNullOrEmpty()) { /* allow typing */ } }

        homeTile("🔧", "الصيانة", "تسجيل وإدارة الأعطال", 0xFF0878D1.toInt()) { addRepair() }
        homeTile("👥", "الزبائن", "إدارة الحسابات والأرصدة", 0xFF279A35.toInt()) { showCustomers() }
        homeTile("📊", "التقارير والإحصائيات", "يومية • شهرية", 0xFF5522C8.toInt()) { showReports() }
        homeTile("🛒", "المشتريات", "تسجيل مشتريات ومصروفات", 0xFFEF7900.toInt()) { addMovementWithKind("شراء") }
        homeTile("💰", "المبيعات", "تسجيل حركة بيع", 0xFF078C99.toInt()) { addMovementWithKind("بيع") }
        homeTile("🛡️", "الضمان", "متابعة إيصالات الضمان", 0xFFD41455.toInt()) { showRepairs() }
        homeTile("⚙️", "الإعدادات", "النسخ الاحتياطي والاستعادة", 0xFF52647A.toInt()) { showSettings() }
        homeTile("🟢", "إرسال الفواتير", "مشاركة عبر واتساب", 0xFF159B62.toInt()) { showRepairs() }

        val totals = db.report("شهري").lines()
        val salesLine = totals.firstOrNull { it.startsWith("المبيعات:") } ?: "المبيعات: 0.00 ج.م"
        val profitLine = totals.firstOrNull { it.startsWith("الربح التقديري من الحركات:") } ?: "الربح التقديري: 0.00 ج.م"
        val summary = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(12, 14, 12, 14)
            background = roundedBackground(0xFFE2ECFF.toInt(), 0xFFC6D9FF.toInt(), 18)
        }
        summary.addView(TextView(this).apply {
            text = "📈\n$salesLine"; textSize = 14f; typeface = Typeface.DEFAULT_BOLD
            setTextColor(0xFF174CA6.toInt()); gravity = Gravity.CENTER; setPadding(4, 4, 4, 4)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        summary.addView(TextView(this).apply {
            text = "\n$profitLine"; textSize = 13f; typeface = Typeface.DEFAULT_BOLD
            setTextColor(0xFF208B39.toInt()); gravity = Gravity.CENTER; setPadding(4, 4, 4, 4)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        content.addView(summary, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 4; bottomMargin = 12 })

        val footer = TextView(this).apply {
            text = "📍 الفرع الأول: محطة ٤   |   الفرع الثاني: نجع اللزد\n☎ 01151862782   |   01023590272"
            textSize = 15f; typeface = Typeface.DEFAULT_BOLD; setTextColor(-1)
            gravity = Gravity.CENTER; setPadding(12, 16, 12, 16)
            background = roundedBackground(navy, 0xFF0B2D54.toInt(), 18)
            setOnClickListener { val i = Intent(Intent.ACTION_DIAL, Uri.parse("tel:01151862782")); startActivity(i) }
        }
        content.addView(footer, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 8 })
        text("الإصدار 1.2 • بياناتك محفوظة محلياً على هذا الهاتف", 12f)
    }

    private fun roundedBackground(start: Int, end: Int, radius: Int): GradientDrawable =
        GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(start, end)).apply {
            cornerRadius = radius.toFloat()
        }

    private fun homeTile(icon: String, title: String, subtitle: String, color: Int, action: () -> Unit) {
        if (tileCount % 2 == 0) {
            tileRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            content.addView(tileRow, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 8 })
        }
        val tile = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(12, 14, 12, 14); background = roundedBackground(color, color, 18)
            isClickable = true; isFocusable = true; setOnClickListener { action() }
        }
        tile.addView(TextView(this).apply { text = icon; textSize = 29f; gravity = Gravity.CENTER; setTextColor(-1) })
        tile.addView(TextView(this).apply { text = title; textSize = 18f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; setTextColor(-1); setPadding(2, 4, 2, 2) })
        tile.addView(TextView(this).apply { text = subtitle; textSize = 12f; gravity = Gravity.CENTER; setTextColor(-1) })
        tileRow?.addView(tile, LinearLayout.LayoutParams(0, -2, 1f).apply { if (tileCount % 2 == 0) rightMargin = 5 else leftMargin = 5 })
        tileCount++
    }

    private fun addMovementWithKind(kind: String) {
        base("تسجيل $kind")
        val customer = customerField("اكتب اسم الزبون أو المورد (تظهر الأسماء المسجلة)")
        val amount = field("المبلغ بالجنيه المصري *")
        val note = field("بيان الحركة")
        button("حفظ $kind") {
            val value = amount.text.toString().toDoubleOrNull()
            if (value == null || value <= 0) toast("أدخل مبلغاً صحيحاً")
            else { if (kind == "بيع" && customer.text.isNotBlank()) db.ensureCustomer(customer.text.toString()); db.addMovement(customer.text.toString(), kind, value, note.text.toString()); toast("تم حفظ الحركة وربطها باسم الزبون"); showHome() }
        }
        button("رجوع للرئيسية") { showHome() }
    }

    private fun showSettings() {
        base("الإعدادات والنسخ الاحتياطي")
        text("إدارة بيانات التطبيق المحفوظة على هذا الهاتف", 15f)
        button("☁️ نسخ احتياطي إلى Google Drive") { createBackup() }
        button("🔄 اختيار مجلد Google Drive وتفعيل النسخ التلقائي") { chooseDriveBackupFolder() }
        button("استعادة نسخة احتياطية") { restoreBackup() }
        button("سجل الحركات المالية") { showMovements() }
        button("الرئيسية") { showHome() }
    }

    private fun showSearchResults(query: String) {
        base("نتائج البحث: $query")
        section("الزبائن")
        val customers = db.customers(query)
        if (customers.isEmpty()) text("لا توجد نتائج للزبائن", 14f) else customers.forEach { text("👤  $it", 14f) }
        section("أجهزة الصيانة")
        val repairs = db.repairRecords(query)
        if (repairs.isEmpty()) text("لا توجد أجهزة مطابقة", 14f) else repairs.forEach { r ->
            text("إيصال #${r.id} • ${r.customer} • ${r.device} ${r.model} • ${r.status}", 14f)
            button("تعديل بيانات الإيصال") { editRepair(r) }
            button("إرسال الفاتورة عبر واتساب") { shareInvoice(r) }
        }
        button("بحث جديد") { showHome() }
    }
    private fun showCustomerLedger(name: String) {
        base("كشف حساب الزبون: $name")
        val rows = db.customerLedger(name)
        val totalDebt = rows.filter { it.source == "حركة" && it.kind == "دين" }.sumOf { it.amount }
        val totalPaid = rows.filter { it.source == "حركة" && it.kind == "سداد" }.sumOf { it.amount }
        text("الزبون: $name",18f,true)
        text("الرصيد الحالي: ${fmt(db.customerBalance(name))} ج.م",17f,true)
        button("➕ تسجيل مبلغ وصل من الزبون (سداد)") { addCustomerReceipt(name) }
        button("تسجيل سعر صيانة / تعديل فاتورة") { showRepairsForCustomer(name) }
        section("كل المعاملات والفواتير")
        if (rows.isEmpty()) text("لا توجد معاملات مسجلة لهذا الزبون") else rows.forEach { item ->
            val card=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(12,10,12,10); setBackgroundColor(-1) }
            card.addView(TextView(this).apply { text="${item.kind} • ${item.source} #${item.id}\n${fmt(item.amount)} ج.م\n${item.note}\n${item.createdAt}"; textSize=14f; setTextColor(ink) })
            if (item.source == "حركة") {
                val movement = db.movementRecords().firstOrNull { it.id == item.id }
                if (movement != null) card.addView(Button(this).apply { text="تعديل الحركة"; isAllCaps=false; setOnClickListener { editMovement(movement) } })
            } else {
                val repair = db.repairRecords().firstOrNull { it.id == item.repairId }
                if (repair != null) card.addView(Button(this).apply { text="تعديل سعر الصيانة والمبلغ المحصل"; isAllCaps=false; setOnClickListener { editRepair(repair) } })
            }
            content.addView(card,LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=8 })
        }
        button("رجوع إلى الزبائن") { showCustomers() }
    }
    private fun addCustomerReceipt(name: String) {
        base("تسجيل تحصيل من $name")
        text("اسم الزبون: $name",17f,true)
        val amount=field("المبلغ الذي وصل من الزبون بالجنيه *")
        val note=field("بيان التحصيل (مثلاً دفعة من الحساب)")
        button("حفظ التحصيل") { val value=amount.text.toString().toDoubleOrNull(); if(value==null||value<=0) toast("أدخل مبلغاً صحيحاً") else { db.addMovement(name,"سداد",value,note.text.toString().ifBlank { "تحصيل من حساب الزبون" }); toast("تم تسجيل التحصيل وتحديث الرصيد"); showCustomerLedger(name) } }
        button("إلغاء") { showCustomerLedger(name) }
    }
    private fun showRepairsForCustomer(name: String) {
        base("فواتير صيانة $name")
        val rows=db.repairRecords(name).filter { it.customer.equals(name,true) }
        if(rows.isEmpty()) text("لا توجد فواتير صيانة لهذا الزبون") else rows.forEach { r ->
            text("فاتورة #${r.id} • ${r.device} • الإجمالي ${fmt(r.cost)} • المدفوع ${fmt(r.paid)} • المتبقي ${fmt(r.remaining)}")
            button("تعديل السعر والتحصيل") { editRepair(r) }
        }
        button("رجوع لكشف الحساب") { showCustomerLedger(name) }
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
        fun refresh(q:String) { results.removeAllViews(); val rows=db.customers(q); if(rows.isEmpty()) results.addView(TextView(this).apply { text="لا توجد نتائج"; setTextColor(ink); setPadding(8,14,8,14) }) else rows.forEach { row ->
            val name = row.substringAfter("👤  ").substringBefore(" | ")
            results.addView(TextView(this).apply { text="👤  $row\nاضغط لعرض كشف الحساب والمعاملات"; textSize=15f; setTextColor(ink); setPadding(12,14,12,14); setBackgroundColor(-1); setOnClickListener { showCustomerLedger(name) } },LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=6 })
        } }
        search.addTextChangedListener(SimpleWatcher { refresh(it) }); refresh("")
        button("إضافة زبون") { addCustomer() }; button("الرئيسية") { showHome() }
    }
    private fun addMovement() {
        base("تسجيل حركة مالية")
        val customer=customerField("اكتب اسم الزبون أو المورد (تظهر الأسماء المسجلة)")
        val kinds=arrayOf("دين","سداد","بيع","شراء","مصروف")
        val spinner=Spinner(this).apply { adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,kinds) }; content.addView(spinner)
        val amount=field("المبلغ بالجنيه المصري *"); val note=field("بيان الحركة")
        button("حفظ الحركة") { val v=amount.text.toString().toDoubleOrNull(); if(v==null||v<=0) toast("أدخل مبلغاً صحيحاً") else { if (spinner.selectedItem.toString() == "بيع" && customer.text.isNotBlank()) db.ensureCustomer(customer.text.toString()); db.addMovement(customer.text.toString(),spinner.selectedItem.toString(),v,note.text.toString()); toast("تم حفظ الحركة وربطها باسم الزبون"); showHome() } }
        button("رجوع") { showHome() }
    }
    private fun addRepair() {
        base("استلام جهاز للصيانة")
        val customer=customerField("اسم الزبون * — اختر من الأسماء المسجلة أو أضف زبوناً أولاً"); val phone=field("رقم الهاتف"); val device=field("نوع الجهاز * — شاشة / ريسيفر / غيره")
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
                card.addView(Button(this).apply { text="✏️ تعديل الفاتورة / إيصال الاستلام والتسليم"; isAllCaps=false; setOnClickListener { editRepair(r) } })
                card.addView(Button(this).apply { text="إرسال الفاتورة عبر واتساب"; isAllCaps=false; setOnClickListener { shareInvoice(r) } })
                results.addView(card,LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=10 })
            }
        }
        search.addTextChangedListener(SimpleWatcher { refresh(it) }); refresh("")
        button("استلام جهاز جديد") { addRepair() }; button("الرئيسية") { showHome() }
    }
    private fun editRepair(r: RepairRecord) {
        base("تعديل الفاتورة وإيصال الاستلام والتسليم #${r.id}")
        text("يمكنك تعديل بيانات الزبون والجهاز والعطل وحالة الاستلام أو التسليم والضمان. المبالغ المالية تُعدّل من سجل الحركات حتى لا يتكرر قيد الحساب.", 13f)
        val customer=customerField("اسم الزبون * — اختر من الأسماء المسجلة أو أضف زبوناً أولاً").apply { setText(r.customer) }
        val phone=field("رقم الهاتف").apply { setText(r.phone) }
        val device=field("نوع الجهاز *").apply { setText(r.device) }
        val model=field("الموديل").apply { setText(r.model) }
        val fault=field("وصف العطل").apply { setText(r.fault) }
        val statuses=arrayOf("تم الاستلام","تحت الفحص","تحت الصيانة","جاهز للتسليم","تم التسليم")
        val status=Spinner(this).apply { adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,statuses); setSelection(statuses.indexOf(r.status).coerceAtLeast(0)) }; content.addView(status)
        val warranty=field("مدة الضمان بالأيام").apply { setText(r.warrantyDays.toString()) }
        val cost=field("تعديل إجمالي سعر الصيانة").apply { setText(r.cost.toString()) }
        val paid=field("تعديل المبلغ الذي وصل من الزبون").apply { setText(r.paid.toString()) }
        text("سيتم تسجيل فرق السعر أو التحصيل في كشف الحساب تلقائياً.",13f,true)
        button("حفظ التعديلات") {
            val w=warranty.text.toString().toIntOrNull(); val c=cost.text.toString().toDoubleOrNull(); val p=paid.text.toString().toDoubleOrNull()
            if(customer.text.isBlank()||device.text.isBlank()||w==null||w<0||c==null||p==null||c<0||p<0||p>c) toast("راجع الاسم والجهاز والضمان والأسعار؛ المدفوع لا يتجاوز الإجمالي")
            else { db.updateRepair(r.id,customer.text.toString(),phone.text.toString(),device.text.toString(),model.text.toString(),fault.text.toString(),status.selectedItem.toString(),w); db.updateRepairAmounts(r.id,c,p); toast("تم تعديل الفاتورة وتحديث كشف الحساب"); showRepairs() }
        }
        button("إلغاء") { showRepairs() }
    }
    private fun shareInvoice(r: RepairRecord) {
        try {
            val width = 1080; val height = 1420
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap); canvas.drawColor(Color.rgb(245, 248, 252))
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            fun rect(top: Float, bottom: Float, color: Int) { paint.color=color; canvas.drawRoundRect(RectF(48f,top,width-48f,bottom),24f,24f,paint) }
            fun line(label: String, value: String, y: Float, index: Int) {
                paint.color = if (index % 2 == 0) Color.rgb(232,241,250) else Color.WHITE
                canvas.drawRect(76f,y-48f,width-76f,y+18f,paint)
                paint.color=Color.rgb(28,55,78); paint.textSize=34f; paint.typeface=Typeface.create("sans-serif",Typeface.BOLD); paint.textAlign=Paint.Align.RIGHT
                canvas.drawText(label,width-105f,y,paint)
                paint.typeface=Typeface.create("sans-serif",Typeface.NORMAL); paint.textAlign=Paint.Align.LEFT
                canvas.drawText(value,105f,y,paint)
            }
            rect(40f,245f,Color.rgb(13,65,112))
            paint.color=Color.WHITE; paint.textAlign=Paint.Align.CENTER; paint.typeface=Typeface.DEFAULT_BOLD; paint.textSize=54f
            canvas.drawText("الفادي للصيانة",width/2f,125f,paint)
            paint.textSize=32f; paint.typeface=Typeface.DEFAULT
            canvas.drawText("فاتورة / إيصال صيانة رقم #${r.id}",width/2f,190f,paint)
            rect(275f,1110f,Color.WHITE)
            val rows = listOf(
                "اسم الزبون" to r.customer, "رقم الهاتف" to r.phone.ifBlank { "—" },
                "الجهاز" to "${r.device} ${r.model}".trim(), "وصف العطل" to r.fault.ifBlank { "—" },
                "حالة الجهاز" to r.status, "تاريخ التسجيل" to r.createdAt,
                "إجمالي الصيانة" to "${fmt(r.cost)} جنيه", "المبلغ المدفوع" to "${fmt(r.paid)} جنيه",
                "المبلغ المتبقي" to "${fmt(r.remaining)} جنيه", "مدة الضمان" to "${r.warrantyDays} يوم"
            )
            var y=355f; rows.forEachIndexed { i, pair -> line(pair.first,pair.second,y,i); y += 72f }
            rect(1150f,1335f,Color.rgb(13,65,112))
            paint.color=Color.WHITE; paint.textAlign=Paint.Align.CENTER; paint.textSize=30f
            canvas.drawText("صيانة فورية  •  قطع غيار أصلية  •  بالضمان",width/2f,1218f,paint)
            canvas.drawText("الفرع الأول: محطة ٤  |  الفرع الثاني: نجع اللزد",width/2f,1270f,paint)
            canvas.drawText("01151862782  |  01023590272",width/2f,1315f,paint)
            val dir=File(filesDir,"invoices").apply { mkdirs() }
            val file=File(dir,"invoice_${r.id}.jpg")
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG,94,it) }; bitmap.recycle()
            val uri=FileProvider.getUriForFile(this,"$packageName.fileprovider",file)
            val intent=Intent(Intent.ACTION_SEND).apply { type="image/jpeg"; putExtra(Intent.EXTRA_STREAM,uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION); setPackage("com.whatsapp") }
            try { startActivity(intent) } catch (_:Exception) {
                val chooser=Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type="image/jpeg"; putExtra(Intent.EXTRA_STREAM,uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) },"إرسال الفاتورة كصورة")
                startActivity(chooser)
            }
        } catch (e: Exception) { toast("تعذر تجهيز صورة الفاتورة: ${e.localizedMessage}") }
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
        val items=db.movementRecords()
        if(items.isEmpty()) text("لا توجد حركات مسجلة") else items.forEach { m ->
            val card=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(10,8,10,8); setBackgroundColor(-1) }
            card.addView(TextView(this).apply { text="${m.kind} #${m.id} | ${m.customer.ifBlank { "عام" }}\n${fmt(m.amount)} ج.م | ${m.note}\n${m.createdAt}"; textSize=14f; setTextColor(ink) })
            card.addView(Button(this).apply { text="✏️ تعديل الإيصال / الحركة"; isAllCaps=false; setOnClickListener { editMovement(m) } })
            content.addView(card,LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=8 })
        }
        button("تسجيل حركة") { addMovement() }; button("الرئيسية") { showHome() }
    }
    private fun editMovement(m: MovementRecord) {
        base("تعديل إيصال مالي #${m.id}")
        val customer=customerField("اسم الزبون أو المورد").apply { setText(m.customer) }
        val kinds=arrayOf("دين","سداد","بيع","شراء","مصروف")
        val spinner=Spinner(this).apply { adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,kinds); setSelection(kinds.indexOf(m.kind).coerceAtLeast(0)) }; content.addView(spinner)
        val amount=field("المبلغ بالجنيه المصري").apply { setText(m.amount.toString()) }
        val note=field("بيان الحركة").apply { setText(m.note) }
        button("حفظ التعديلات") {
            val value=amount.text.toString().toDoubleOrNull()
            if(value==null||value<=0) toast("أدخل مبلغاً صحيحاً")
            else { db.updateMovement(m.id,customer.text.toString(),spinner.selectedItem.toString(),value,note.text.toString()); toast("تم تعديل الإيصال وتحديث رصيد الزبون"); showMovements() }
        }
        button("إلغاء") { showMovements() }
    }
    private fun chooseDriveBackupFolder() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        try { startActivityForResult(intent, driveFolderCode) }
        catch (e: Exception) { toast("تعذر فتح اختيار مجلد Drive: ${e.localizedMessage}") }
    }

    private fun enableAutomaticDriveBackup(treeUri: Uri) {
        getSharedPreferences("drive_backup", MODE_PRIVATE).edit()
            .putString("tree_uri", treeUri.toString()).apply()
        val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        val periodic = PeriodicWorkRequestBuilder<DriveBackupWorker>(24, TimeUnit.HOURS)
            .setConstraints(constraints).build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "alfadi_drive_backup", ExistingPeriodicWorkPolicy.UPDATE, periodic
        )
        val immediate = OneTimeWorkRequestBuilder<DriveBackupWorker>()
            .setConstraints(constraints).build()
        WorkManager.getInstance(this).enqueue(immediate)
        toast("تم تفعيل النسخ التلقائي يومياً عند توفر الإنترنت")
    }

    private fun createBackup() {
        AlertDialog.Builder(this)
            .setTitle("نسخ احتياطي إلى Google Drive")
            .setMessage("اختر Google Drive من شاشة حفظ الملف، ثم اختر حساب Gmail والمجلد الذي تريد حفظ النسخة فيه. يمكنك استعادة الملف لاحقاً من زر استعادة نسخة احتياطية.")
            .setNegativeButton("إلغاء", null)
            .setPositiveButton("متابعة") { _, _ ->
                val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "application/octet-stream"
                    putExtra(Intent.EXTRA_TITLE, "نسخة-احتياطية-الفادي-للصيانة.db")
                }
                startActivityForResult(intent, backupCode)
            }
            .show()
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
            if(requestCode==driveFolderCode) {
                val flags = data.flags and (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                contentResolver.takePersistableUriPermission(uri, flags)
                enableAutomaticDriveBackup(uri)
            }
            else if(requestCode==backupCode) { val source=getDatabasePath("alfadi.db"); contentResolver.openOutputStream(uri)?.use { out -> FileInputStream(source).use { it.copyTo(out) } }; toast("تم حفظ ملف النسخة الاحتياطية في المكان الذي اخترته") }
            else if(requestCode==restoreCode) { db.close(); val target=getDatabasePath("alfadi.db"); contentResolver.openInputStream(uri)?.use { input -> FileOutputStream(target).use { input.copyTo(it) } }; db=DatabaseHelper(this); toast("تمت استعادة النسخة الاحتياطية"); showHome() }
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
