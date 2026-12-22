package ai.celif.app
import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.provider.Settings
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.graphics.Color
import android.widget.*
import org.json.JSONObject
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import java.util.Locale
import kotlin.concurrent.thread
class MainActivity : Activity(), TextToSpeech.OnInitListener {
 private lateinit var log: TextView
 private lateinit var input: EditText
 private lateinit var key: EditText
 private lateinit var provider: Spinner
 private var tts: TextToSpeech? = null
 private val prefs by lazy { getSharedPreferences("celif", MODE_PRIVATE) }
 override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState)
  tts=TextToSpeech(this,this)
  val root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(20,22,20,20); setBackgroundColor(Color.rgb(17,18,25)) }
  fun label(s:String)=TextView(this).apply { text=s; setTextColor(Color.WHITE); textSize=17f; setPadding(0,8,0,8) }
  fun btn(s:String, action:()->Unit)=Button(this).apply { text=s; setOnClickListener { action() } }
  root.addView(label("CELIF AI • Personal Assistant"))
  provider=Spinner(this); val choices=listOf("Gemini", "NVIDIA (OpenAI compatible)"); provider.adapter=ArrayAdapter(this,android.R.layout.simple_spinner_dropdown_item,choices); root.addView(provider)
  key=EditText(this).apply { hint="API key (saved on this device)"; setSingleLine(); setText(prefs.getString("key","")); setTextColor(Color.WHITE); setHintTextColor(Color.LTGRAY) }; root.addView(key)
  root.addView(btn("Save API key") { prefs.edit().putString("key",key.text.toString().trim()).apply(); Toast.makeText(this,"Saved locally",Toast.LENGTH_SHORT).show() })
  log=label("CELIF ready. Ask a question or speak.").apply { textSize=15f }
  root.addView(ScrollView(this).apply { addView(log) }, LinearLayout.LayoutParams(-1,0,1f))
  input=EditText(this).apply { hint="Ask CELIF..."; setTextColor(Color.WHITE); setHintTextColor(Color.LTGRAY) }; root.addView(input)
  val buttons=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL }
  buttons.addView(btn("Send") { ask(input.text.toString()) }, LinearLayout.LayoutParams(0,-2,1f))
  buttons.addView(btn("Voice") { startActivityForResult(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE,"hi-IN"),101) }, LinearLayout.LayoutParams(0,-2,1f))
  buttons.addView(btn("File") { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type="*/*" },102) }, LinearLayout.LayoutParams(0,-2,1f))
  root.addView(buttons)
  root.addView(btn("Enable phone controls") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) })
  root.addView(btn("Control help") { log.text="Enable CELIF Accessibility. Then send: tap 300 500, swipe 300 900 300 200, type Hello, back, home. Commands run only when you press Send." })
  setContentView(root)
 }
 private fun ask(raw:String) { val message=raw.trim(); if(message.isEmpty()) return; input.setText("")
  val access=CelifAccessibility.instance
  val parts=message.split(" ")
  if(parts[0].lowercase() in listOf("tap","swipe","type","back","home")) {
   if(access==null) { log.text="Enable CELIF Accessibility in Android Settings first."; return }
   val ok=try { when(parts[0].lowercase()) { "tap"-> access.tap(parts[1].toFloat(),parts[2].toFloat()); "swipe"->access.swipe(parts[1].toFloat(),parts[2].toFloat(),parts[3].toFloat(),parts[4].toFloat()); "type"->access.type(message.substringAfter(" ")); "back"->access.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK); else->access.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME) } } catch(e:Exception){false}
   log.text="Control command: ${if(ok) "sent" else "failed"}"; return
  }
  val apiKey=key.text.toString().trim(); if(apiKey.isBlank()){log.text="Enter your API key first."; return}
  log.text="You: $message\n\nCELIF: Thinking..."
  val selected=provider.selectedItemPosition
  thread { try {
   val url=if(selected==0) "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent" else "https://integrate.api.nvidia.com/v1/chat/completions"
   val conn=URL(url).openConnection() as HttpsURLConnection; conn.requestMethod="POST"; conn.connectTimeout=20000; conn.readTimeout=40000; conn.doOutput=true; conn.setRequestProperty("Content-Type","application/json")
   if(selected==0) conn.setRequestProperty("x-goog-api-key",apiKey) else conn.setRequestProperty("Authorization","Bearer $apiKey")
   val payload=if(selected==0) JSONObject().put("contents",org.json.JSONArray().put(JSONObject().put("parts",org.json.JSONArray().put(JSONObject().put("text",message))))) else JSONObject().put("model","meta/llama-3.1-8b-instruct").put("messages",org.json.JSONArray().put(JSONObject().put("role","user").put("content",message))).put("max_tokens",512)
   conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
   val stream=if(conn.responseCode in 200..299) conn.inputStream else conn.errorStream
   val response=stream.bufferedReader().use { it.readText() }; val json=JSONObject(response)
   val answer=if(conn.responseCode !in 200..299) "API error ${conn.responseCode}: ${json.optString("error",response).take(500)}" else if(selected==0) json.getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text") else json.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
   runOnUiThread { log.text="You: $message\n\nCELIF: $answer"; if(conn.responseCode in 200..299) tts?.speak(answer,TextToSpeech.QUEUE_FLUSH,null,"celif") }
  } catch(e:Exception){ runOnUiThread { log.text="Connection failed: ${e.message}" } } }
 }
 @Deprecated("Legacy activity result API") override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) { super.onActivityResult(requestCode,resultCode,data); if(resultCode!=RESULT_OK)return
  if(requestCode==101) { val spoken=data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull(); if(spoken!=null) { input.setText(spoken); ask(spoken) } }
  if(requestCode==102) { val uri=data?.data; log.text="Selected file: ${uri ?: "none"}. File parsing and AI attachment are not implemented yet." }
 }
 override fun onInit(status:Int) { if(status==TextToSpeech.SUCCESS) tts?.language=Locale("hi","IN") }
 override fun onDestroy() { tts?.shutdown(); super.onDestroy() }
}