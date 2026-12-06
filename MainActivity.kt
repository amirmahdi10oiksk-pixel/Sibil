package ir.sibil.assistant

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {

    private var recognizer: SpeechRecognizer? = null
    private lateinit var status: TextView
    private lateinit var heard: TextView

    // اسم فارسی اپ -> کلمه‌هایی که در اسم یا پکیج اپ می‌گردیم
    private val aliases = mapOf(
        "اینستاگرام" to listOf("instagram"),
        "تلگرام" to listOf("telegram"),
        "واتساپ" to listOf("whatsapp"),
        "واتس اپ" to listOf("whatsapp"),
        "یوتیوب" to listOf("youtube"),
        "کروم" to listOf("chrome"),
        "گوگل کروم" to listOf("chrome"),
        "مرورگر" to listOf("chrome", "browser"),
        "دوربین" to listOf("camera"),
        "تنظیمات" to listOf("settings"),
        "نقشه" to listOf("maps"),
        "گوگل مپ" to listOf("maps"),
        "پیامک" to listOf("messaging", "messages", "mms"),
        "پیام ها" to listOf("messaging", "messages", "mms"),
        "مخاطبین" to listOf("contacts"),
        "ماشین حساب" to listOf("calculator"),
        "ساعت" to listOf("clock"),
        "گالری" to listOf("gallery", "photos"),
        "عکس ها" to listOf("photos", "gallery"),
        "جیمیل" to listOf("gmail"),
        "پلی استور" to listOf("vending", "play store"),
        "گوگل پلی" to listOf("vending", "play store"),
        "اسپاتیفای" to listOf("spotify"),
        "توییتر" to listOf("twitter", "com.twitter"),
        "ایکس" to listOf("twitter", "com.twitter"),
        "بله" to listOf("bale"),
        "ایتا" to listOf("eitaa"),
        "روبیکا" to listOf("rubika"),
        "اسنپ" to listOf("snapp"),
        "دیوار" to listOf("divar"),
        "شماره گیر" to listOf("dialer"),
        "تماس" to listOf("dialer")
    )

    private val callA = Regex("^(?:به\\s+)?(.+?)\\s+(?:زنگ بزن|تماس بگیر|زنگ بزنم)$")
    private val callB = Regex("^(?:زنگ بزن|تماس بگیر)\\s+(?:به|با)\\s+(.+)$")
    private val smsB = Regex("^(?:پیامک|اس ام اس|پیام|مسیج)\\s+(?:بده|بفرست|بنویس|بزن)\\s+(?:به|برای)\\s+(.+?)\\s+که\\s+(.+)$")
    private val smsA = Regex("^(?:به|برای)\\s+(.+?)\\s+(?:یه |یک )?(?:پیامک|اس ام اس|پیام|مسیج)?\\s*(?:بنویس|بفرست|بده|بزن)(?:\\s+که)?\\s+(.+)$")
    private val openB = Regex("^(?:باز کن|باز بکن)\\s+(.+)$")
    private val openA = Regex("^(?:لطفا\\s+)?(.+?)(?:\\s+(?:رو|را))?\\s+(?:باز کن|باز بکن|اجرا کن|باز کنید)$")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val d = resources.displayMetrics.density
        fun dp(x: Int) = (x * d).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(24), dp(24), dp(24))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setBackgroundColor(Color.WHITE)
        }
        val title = TextView(this).apply {
            text = "سیبیل"
            textSize = 40f
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#1B5E20"))
        }
        status = TextView(this).apply {
            text = "دکمه رو بزن و دستور بده.\nمثلاً: «اینستاگرام رو باز کن»"
            textSize = 18f
            gravity = Gravity.CENTER
            setPadding(0, dp(24), 0, dp(12))
            setTextColor(Color.DKGRAY)
        }
        heard = TextView(this).apply {
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(24))
            setTextColor(Color.GRAY)
        }
        val btn = Button(this).apply {
            text = "🎤 بگو"
            textSize = 24f
            setOnClickListener { startListening() }
        }
        root.addView(title)
        root.addView(status)
        root.addView(heard)
        root.addView(btn)
        setContentView(root)

        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED ||
            checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.READ_CONTACTS), 1
            )
        }
    }

    private fun startListening() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1)
            status.text = "اول اجازه‌ی میکروفون رو بده، بعد دوباره دکمه رو بزن."
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            status.text = "تشخیص گفتار روی این گوشی در دسترس نیست."
            return
        }
        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(this).also { r ->
            r.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) { status.text = "گوش می‌دم..." }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
                override fun onError(error: Int) {
                    status.text = when (error) {
                        12, 13 -> "بسته‌ی زبان فارسی روی گوشی نیست. در تنظیمات صدای گوگل، تشخیص گفتار آفلاین رو باز کن و فارسی رو دانلود کن."
                        else -> "نشنیدم، دوباره امتحان کن. (کد $error)"
                    }
                }
                override fun onResults(results: Bundle?) {
                    val text = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                    if (text.isNullOrBlank()) {
                        status.text = "چیزی نشنیدم."
                    } else {
                        handle(text)
                    }
                }
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            }
            r.startListening(intent)
        }
    }

    private fun norm(s: String): String =
        s.replace('ي', 'ی').replace('ك', 'ک').replace('\u200c', ' ')
            .replace(Regex("[\\u064B-\\u065F\\u0670]"), "")
            .replace(Regex("[؟?!.,،]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .lowercase()

    private fun handle(raw: String) {
        val t = norm(raw)
        heard.text = "شنیدم: $raw"

        callB.find(t)?.let { callContact(it.groupValues[1]); return }
        callA.find(t)?.let { callContact(it.groupValues[1]); return }
        smsB.find(t)?.let { sendSms(it.groupValues[1], it.groupValues[2]); return }
        smsA.find(t)?.let { sendSms(it.groupValues[1], it.groupValues[2]); return }
        openB.find(t)?.let { openApp(it.groupValues[1]); return }
        openA.find(t)?.let { openApp(it.groupValues[1]); return }

        status.text = "نفهمیدم. مثلاً بگو:\n«تلگرام رو باز کن»\n«به علی بنویس دیر میام»\n«به مامان زنگ بزن»"
    }

    private fun openApp(spoken: String) {
        val target = norm(spoken)
        val pm = packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(launcher, 0)
        val words = (aliases[target] ?: emptyList()) + target

        var found: String? = null
        // اول تطبیق دقیق اسم اپ
        for (a in apps) {
            val label = norm(a.loadLabel(pm).toString())
            if (words.any { label == it }) { found = a.activityInfo.packageName; break }
        }
        // بعد تطبیق جزئی
        if (found == null) {
            for (a in apps) {
                val label = norm(a.loadLabel(pm).toString())
                val pkg = a.activityInfo.packageName.lowercase()
                if (words.any { label.contains(it) || pkg.contains(it) }) {
                    found = a.activityInfo.packageName; break
                }
            }
        }
        val launch = found?.let { pm.getLaunchIntentForPackage(it) }
        if (launch == null) {
            status.text = "اپ «$spoken» رو پیدا نکردم."
            return
        }
        status.text = "دارم «$spoken» رو باز می‌کنم"
        try { startActivity(launch) } catch (e: Exception) { status.text = "نتونستم باز کنم." }
    }

    private fun findNumber(name: String): String? {
        if (checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) return null
        val target = norm(name)
        val cursor = contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            ),
            null, null, null
        ) ?: return null
        cursor.use {
            while (it.moveToNext()) {
                val n = norm(it.getString(0) ?: "")
                if (n == target || n.contains(target)) return it.getString(1)
            }
        }
        return null
    }

    private fun sendSms(name: String, body: String) {
        val number = findNumber(name)
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + (number ?: "")))
            .putExtra("sms_body", body)
        status.text = if (number != null)
            "پیامک برای «$name» آماده شد:\n$body\n\nفقط دکمه‌ی ارسال رو بزن."
        else
            "مخاطب «$name» رو پیدا نکردم. متن آماده شد، گیرنده رو خودت انتخاب کن."
        try { startActivity(intent) } catch (e: Exception) { status.text = "اپ پیامک پیدا نشد." }
    }

    private fun callContact(name: String) {
        val number = findNumber(name)
        status.text = if (number != null) "شماره‌گیر برای «$name» باز شد."
        else "مخاطب «$name» رو پیدا نکردم."
        if (number != null) {
            try { startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number"))) } catch (e: Exception) {}
        }
    }

    override fun onDestroy() {
        recognizer?.destroy()
        super.onDestroy()
    }
}
