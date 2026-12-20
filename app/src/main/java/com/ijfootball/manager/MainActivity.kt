package com.ijfootball.manager

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.widget.*
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

private val bg = Color.rgb(10, 15, 22)
private val panel = Color.rgb(25, 35, 47)
private val green = Color.rgb(35, 190, 112)
private val white = Color.WHITE

class MainActivity : Activity() {
    private lateinit var root: LinearLayout
    private val prefs by lazy { getSharedPreferences("ijfm", MODE_PRIVATE) }
    private var token: String? = null
    private var clubId: String? = null
    private var clubName = ""
    private var managerName = ""
    private var budget = 1_250_000L
    private var division = 4
    private var reputation = 8
    private var wins = 0
    private var draws = 0
    private var losses = 0
    private var tactic = "counter"
    private var formation = "4-2-3-1"
    private var lastResult = "Sua carreira começa aqui."

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        token = prefs.getString("token", null)
        clubId = prefs.getString("clubId", null)
        clubName = prefs.getString("clubName", "") ?: ""
        managerName = prefs.getString("managerName", "") ?: ""
        if (token == null) showAuth() else loadProfile()
    }

    private fun api(path: String, method: String = "GET", body: JSONObject? = null, auth: Boolean = true, done: (Boolean, JSONObject) -> Unit) {
        thread {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(BuildConfig.API_BASE_URL.trimEnd('/') + path).openConnection() as HttpURLConnection).apply {
                    requestMethod = method; connectTimeout = 12000; readTimeout = 12000
                    setRequestProperty("Content-Type", "application/json")
                    if (auth && token != null) setRequestProperty("Authorization", "Bearer $token")
                    if (body != null) { doOutput = true; outputStream.use { it.write(body.toString().toByteArray()) } }
                }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val response = stream?.bufferedReader()?.use { it.readText() } ?: "{}"
                val obj = try { JSONObject(response) } catch (_: Exception) { JSONObject().put("error", response) }
                runOnUiThread { done(code in 200..299, obj) }
            } catch (e: Exception) {
                runOnUiThread { done(false, JSONObject().put("error", "Não foi possível conectar ao servidor: ${e.message ?: "verifique sua internet"}")) }
            } finally { conn?.disconnect() }
        }
    }

    private fun base(title: String, subtitle: String) {
        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(22, 24, 22, 18); setBackgroundColor(bg) }
        setContentView(ScrollView(this).apply { addView(root) })
        text("IJ FOOTBALL MANAGER", 13, green, true); text(title, 27, white, true); text(subtitle, 13, Color.LTGRAY, false); space(14)
    }
    private fun text(value: String, size: Int, color: Int, bold: Boolean) {
        root.addView(TextView(this).apply { text=value; textSize=size.toFloat(); setTextColor(color); if(bold) setTypeface(null, Typeface.BOLD); setPadding(0,5,0,5) })
    }
    private fun space(h: Int) { root.addView(LinearLayout(this).apply { layoutParams=LinearLayout.LayoutParams(1,h) }) }
    private fun field(hint: String, password: Boolean = false): EditText = EditText(this).apply {
        this.hint=hint; setHintTextColor(Color.LTGRAY); setTextColor(white); textSize=15f
        if(password) inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
        else inputType=android.text.InputType.TYPE_CLASS_TEXT
        setPadding(14,10,14,10); setBackgroundColor(panel)
        root.addView(this, LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=9 })
    }
    private fun card(title: String, body: String) {
        val box = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(15,12,15,12); setBackgroundColor(panel) }
        box.addView(TextView(this).apply { text=title; textSize=16f; setTextColor(white); setTypeface(null,Typeface.BOLD) })
        box.addView(TextView(this).apply { text=body; textSize=13f; setTextColor(Color.LTGRAY); setPadding(0,5,0,0) })
        root.addView(box, LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=10 })
    }
    private fun button(label: String, action: () -> Unit) {
        root.addView(Button(this).apply { text=label; setTextColor(white); setBackgroundColor(Color.rgb(27,112,76)); setOnClickListener { action() } }, LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=7 })
    }
    private fun notice(message: String) { card("INFORMAÇÃO", message) }

    private fun showAuth(message: String = "Crie sua conta de treinador ou entre para continuar.") {
        base("Sua carreira começa aqui", "Entre no universo dos treinadores")
        card("BEM-VINDO", message)
        val name = field("Nome do treinador")
        val email = field("E-mail").apply { inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS }
        val password = field("Senha (mínimo 8 caracteres)", true)
        button("CRIAR CONTA") {
            if(name.text.isBlank() || email.text.isBlank() || password.text.length < 8) { showAuth("Preencha nome, e-mail e senha com pelo menos 8 caracteres."); return@button }
            api("/auth/register", "POST", JSONObject().put("managerName",name.text.toString().trim()).put("email",email.text.toString().trim()).put("password",password.text.toString()), false) { ok, data ->
                if(ok) acceptSession(data) else showAuth(data.optString("error","Falha no cadastro"))
            }
        }
        button("JÁ TENHO CONTA — ENTRAR") {
            if(email.text.isBlank() || password.text.isBlank()) { showAuth("Informe e-mail e senha para entrar."); return@button }
            api("/auth/login", "POST", JSONObject().put("email",email.text.toString().trim()).put("password",password.text.toString()), false) { ok, data ->
                if(ok) acceptSession(data) else showAuth(data.optString("error","Falha no login"))
            }
        }
        text("Servidor configurado: ${BuildConfig.API_BASE_URL}",10,Color.GRAY,false)
    }
    private fun acceptSession(data: JSONObject) {
        token=data.optString("token"); val user=data.optJSONObject("user")
        managerName=user?.let { it.optString("manager_name", it.optString("managerName","Treinador")) } ?: "Treinador"
        prefs.edit().putString("token",token).putString("managerName",managerName).apply()
        loadProfile()
    }
    private fun loadProfile() {
        api("/me") { ok, data ->
            if(!ok) { logout(data.optString("error","Sessão expirada")); return@api }
            val club=data.optJSONObject("club")
            if(club==null || club.isNull("id")) showCreateClub() else {
                clubId=club.optString("id"); clubName=club.optString("name","Meu Clube"); budget=club.optLong("budget",budget); division=club.optInt("division",4); reputation=club.optInt("reputation",8)
                prefs.edit().putString("clubId",clubId).putString("clubName",clubName).apply(); showDashboard()
            }
        }
    }
    private fun showCreateClub(message: String = "Você recebeu uma oportunidade para comandar um clube da divisão regional.") {
        base("Fundar seu clube", "Primeiro passo da carreira")
        card("CONTRATO DE TREINADOR", "$managerName, escolha a identidade do seu clube. Você começará na 4ª divisão com orçamento de R$ 1.250.000.")
        val name=field("Nome do clube (3 a 32 caracteres)")
        button("FUNDAR CLUBE") {
            if(name.text.trim().length !in 3..32) { showCreateClub("O nome precisa ter entre 3 e 32 caracteres."); return@button }
            api("/clubs","POST",JSONObject().put("name",name.text.toString().trim())) { ok,data ->
                if(ok) { clubId=data.optString("id"); clubName=data.optString("name"); budget=data.optLong("budget",budget); prefs.edit().putString("clubId",clubId).putString("clubName",clubName).apply(); loadProfile() }
                else showCreateClub(data.optString("error","Não foi possível fundar o clube"))
            }
        }
        button("SAIR DA CONTA") { logout("") }
    }
    private fun showDashboard() {
        base("Central do treinador", "TEMPORADA 2026 • ${division}ª DIVISÃO")
        card("$clubName", "Treinador: $managerName\nReputação: $reputation/100\nOrçamento: R$ ${"%,d".format(budget)}")
        card("CAMPANHA", "$wins vitórias  •  $draws empates  •  $losses derrotas")
        card("PRÓXIMO COMPROMISSO", "Calendário da liga será carregado do servidor na próxima etapa.")
        card("ÚLTIMO ACONTECIMENTO",lastResult)
        button("TÁTICAS E FORMAÇÃO") { showTactics() }
        button("ELENCO") { showSquad() }
        button("MERCADO DE TRANSFERÊNCIAS") { showMarket() }
        button("LIGAS ONLINE") { showOnline() }
        button("SINCRONIZAR CLUBE") { loadProfile() }
        button("SAIR DA CONTA") { logout("") }
    }
    private fun showTactics() {
        base("Quadro tático", "Defina como sua equipe vai jogar")
        card("FORMAÇÃO ATUAL",formation)
        listOf("4-2-3-1","4-3-3","4-4-2","3-5-2","5-3-2").forEach { f -> button("Formação $f") { formation=f; saveTactics() } }
        card("ESTILO DE JOGO",tacticLabel(tactic))
        listOf("counter" to "Contra-ataque","possession" to "Posse de bola","high_press" to "Pressão alta","wide" to "Jogo pelas laterais","low_block" to "Defesa baixa").forEach { (key,label) -> button(label) { tactic=key; saveTactics() } }
        button("VOLTAR AO CLUBE") { showDashboard() }
    }
    private fun tacticLabel(key:String)=when(key){"counter"->"Contra-ataque";"possession"->"Posse de bola";"high_press"->"Pressão alta";"wide"->"Jogo pelas laterais";else->"Defesa baixa"}
    private fun saveTactics() {
        val id=clubId ?: return
        api("/clubs/$id/tactics","PUT",JSONObject().put("formation",formation).put("tactic",tactic)) { ok,data ->
            if(ok) showTactics() else { notice(data.optString("error","Erro ao salvar tática")); }
        }
    }
    private fun showSquad() {
        base("Elenco", "Dados do elenco do seu clube")
        api("/clubs/${clubId}/players") { ok,data ->
            if(ok) { val arr=data.optJSONArray("players"); if(arr==null || arr.length()==0) notice("Elenco em preparação.") else for(i in 0 until arr.length()) { val p=arr.getJSONObject(i); card("${p.optString("position")} • ${p.optString("full_name")} • ${p.optInt("overall")}","Idade: ${p.optInt("age")} • Moral: ${p.optInt("morale")} • Condição: ${p.optInt("fitness")}%") } }
            else notice(data.optString("error","Não foi possível carregar o elenco"))
        }
        button("VOLTAR AO CLUBE") { showDashboard() }
    }
    private fun showMarket() {
        base("Mercado", "Primeiros passos para reforçar o elenco")
        card("MERCADO EM IMPLEMENTAÇÃO", "A estrutura de contratações será conectada ao banco na próxima entrega. Nenhuma compra demonstrativa será cobrada do seu orçamento real.")
        button("VOLTAR AO CLUBE") { showDashboard() }
    }
    private fun showOnline() {
        base("Universo online", "Ligas públicas e privadas")
        card("LIGAS PÚBLICAS", "Encontre competições abertas e dispute com outros treinadores.")
        button("ATUALIZAR LIGAS") { api("/leagues") { ok,data -> if(ok) notice(data.toString()) else notice(data.optString("error","Ligas indisponíveis")) } }
        val leagueName=field("Nome da liga privada")
        button("CRIAR LIGA PRIVADA") { api("/leagues","POST",JSONObject().put("name",leagueName.text.toString().ifBlank { "$clubName Friends League" }).put("isPrivate",true)) { ok,data -> notice(if(ok) "Liga criada. Código de convite: ${data.optString("invite_code")}" else data.optString("error","Não foi possível criar liga")) } }
        button("VOLTAR AO CLUBE") { showDashboard() }
    }
    private fun logout(message:String) { prefs.edit().clear().apply(); token=null; clubId=null; if(message.isBlank()) showAuth() else showAuth(message) }
}
