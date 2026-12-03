package com.alfanni.maintenance

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Typeface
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
    private val navy = 0xFF173D58.toInt()
    private val blue = 0xFF1976A5.toInt()
    private val ink = 0xFF183447.toInt()
    private val pale = 0xFFF2F6F9.toInt()
    private var tileRow: LinearLayout? = null
    private var tileCount = 0

    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); db = DatabaseHelper(this); showHome() }
    private fun base(title: String) {
        val outer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(pale); layoutDirection = View.LAYOUT_DIRECTION_RTL }
        outer.addView(TextView(this).apply { text = "المركز الفني للصيانة  •  $title"; textSize = 20f; setTextColor(-1); typeface = Typeface.DEFAULT_BOLD; setPadding(20,22,20,22); setBackgroundColor(navy); gravity = Gravity.RIGHT })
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
            text = "⚙️  المركز الفني للصيانة"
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
            text = "📍 قرية الوفاء والأمل     |     ☎ 01066216816"
            textSize = 15f; typeface = Typeface.DEFAULT_BOLD; setTextColor(-1)
            gravity = Gravity.CENTER; setPadding(12, 16, 12, 16)
            background = roundedBackground(navy, 0xFF0B2D54.toInt(), 18)
            setOnClickListener { val i = Intent(Intent.ACTION_DIAL, Uri.parse("tel:01066216816")); startActivity(i) }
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
        val customer = field("اسم الزبون أو المورد (اختياري)")
        val amount = field("المبلغ بالجنيه المصري *")
        val note = field("بيان الحركة")
        button("حفظ $kind") {
            val value = amount.text.toString().toDoubleOrNull()
            if (value == null || value <= 0) toast("أدخل مبلغاً صحيحاً")
            else { db.addMovement(customer.text.toString(), kind, value, note.text.toString()); toast("تم حفظ الحركة"); showHome() }
        }
        button("رجوع للرئيسية") { showHome() }
    }

    private fun showSettings() {
        base("الإعدادات والنسخ الاحتياطي")
        text("إدارة بيانات التطبيق المحفوظة على هذا الهاتف", 15f)
        button("☁️ نسخ احتياطي إلى Google Drive") { createBackup() }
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
        val customer=field("اسم الزبون *").apply { setText(r.customer) }
        val phone=field("رقم الهاتف").apply { setText(r.phone) }
        val device=field("نوع الجهاز *").apply { setText(r.device) }
        val model=field("الموديل").apply { setText(r.model) }
        val fault=field("وصف العطل").apply { setText(r.fault) }
        val statuses=arrayOf("تم الاستلام","تحت الفحص","تحت الصيانة","جاهز للتسليم","تم التسليم")
        val status=Spinner(this).apply { adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,statuses); setSelection(statuses.indexOf(r.status).coerceAtLeast(0)) }; content.addView(status)
        val warranty=field("مدة الضمان بالأيام").apply { setText(r.warrantyDays.toString()) }
        text("الإجمالي: ${fmt(r.cost)} ج.م — المدفوع: ${fmt(r.paid)} ج.م — المتبقي: ${fmt(r.remaining)} ج.م",14f,true)
        button("حفظ التعديلات") {
            val w=warranty.text.toString().toIntOrNull()
            if(customer.text.isBlank()||device.text.isBlank()||w==null||w<0) toast("راجع اسم الزبون والجهاز ومدة الضمان")
            else { db.updateRepair(r.id,customer.text.toString(),phone.text.toString(),device.text.toString(),model.text.toString(),fault.text.toString(),status.selectedItem.toString(),w); toast("تم تعديل الفاتورة والإيصال"); showRepairs() }
        }
        button("إلغاء") { showRepairs() }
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
        val customer=field("اسم الزبون أو المورد").apply { setText(m.customer) }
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
    private fun createBackup() {
        AlertDialog.Builder(this)
            .setTitle("نسخ احتياطي إلى Google Drive")
            .setMessage("اختر Google Drive من شاشة حفظ الملف، ثم اختر حساب Gmail والمجلد الذي تريد حفظ النسخة فيه. يمكنك استعادة الملف لاحقاً من زر استعادة نسخة احتياطية.")
            .setNegativeButton("إلغاء", null)
            .setPositiveButton("متابعة") { _, _ ->
                val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "application/octet-stream"
                    putExtra(Intent.EXTRA_TITLE, "نسخة-احتياطية-المركز-الفني.db")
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
            if(requestCode==backupCode) { val source=getDatabasePath("alfanni.db"); contentResolver.openOutputStream(uri)?.use { out -> FileInputStream(source).use { it.copyTo(out) } }; toast("تم حفظ ملف النسخة الاحتياطية في المكان الذي اخترته") }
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
