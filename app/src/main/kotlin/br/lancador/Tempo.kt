/*
 * Lançador — a previsão do tempo da barra e da tela Previsão do tempo.
 *
 * O tempo vem do Open-Meteo, para a localização aproximada do aparelho; o nome do lugar, do
 * Geocoder do Android; a lua é calculada no aparelho (Lua.kt). Um fio próprio faz a busca:
 * localização, depois o tempo e o nome do lugar ao mesmo tempo. Se o tempo falhar, valem os dados
 * anteriores e a barra mostra a falha; se só o nome do lugar falhar, o item da localização avisa.
 *
 * Copyright (C) 2026 Lucas Antonio Ferreira de Oliveira
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package br.lancador

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.CancellationSignal
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit

/** Uma busca do tempo que deu certo: quando terminou, o tempo (Open-Meteo) e o nome do lugar (null se falhou). */
class Dados(@JvmField val quando: Long, @JvmField val tempo: JSONObject, @JvmField val lugar: String?)

/** Uma falha, com o texto que aparece na barra. */
private class Falha(texto: String) : Exception(texto)

object Tempo {
    /** Idade máxima do tempo: acima disso, atualiza ao aparecer e não abre a tela Previsão do tempo. */
    const val HORA = 3_600_000L

    private const val PRAZO = 15_000L // a busca inteira
    private const val PRAZO_LOCAL = 7_000L // só a localização
    private const val PEDIDO = 1
    private const val LOCAL = Manifest.permission.ACCESS_COARSE_LOCATION
    private const val PREFS = "tempo"
    private const val AGENTE = "Lancador/2.0 github.com/lucasantoniocwb/lancador"
    private const val SEM_PERMISSAO = "Sem permissão de localização"
    private val BR: Locale = Locale.forLanguageTag("pt-BR")

    /** A tela principal, avisada quando o estado muda. */
    @JvmField var principal: Principal? = null

    private val ui = Handler(Looper.getMainLooper())
    private var fio: Handler? = null
    private var app: Context? = null
    private var prefs: SharedPreferences? = null

    // Só o fio principal mexe nestes.
    var dados: Dados? = null
        private set
    var falha: String? = null
        private set
    var atualizando = false
        private set

    /** O usuário tocou na barra e espera: a tela fica travada até abrir os detalhes ou falhar. */
    var esperando = false
        private set
    private var esperarAposPermissao = false

    /** Na primeira vez, liga o fio e lê o último tempo guardado. */
    fun iniciar(c: Context) {
        if (fio != null) return
        val t = HandlerThread("tempo")
        t.start()
        fio = Handler(t.looper)
        app = c.applicationContext
        val p = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        // Chaves de uma versão de teste anterior, que buscava a lua na rede.
        p.edit().remove("lua").remove("lua_url").remove("lua_expira").remove("lua_modificado").remove("lua_dados").apply()
        val q = p.getLong("quando", 0)
        val tempo = p.getString("tempo", null)
        if (q > 0 && tempo != null) {
            try {
                dados = Dados(q, JSONObject(tempo), p.getString("lugar", null))
            } catch (e: Exception) {
            }
        }
    }

    /** Se o tempo for de menos de uma hora. */
    fun recente(): Boolean {
        val d = dados ?: return false
        val idade = System.currentTimeMillis() - d.quando
        return idade in 0 until HORA
    }

    /** A tela inicial apareceu: atualiza, sem travar nada, se o tempo tiver mais de uma hora. */
    fun verificar(a: Activity) {
        if (atualizando || recente()) return
        if (a.checkSelfPermission(LOCAL) == PackageManager.PERMISSION_GRANTED) return atualizar(false)
        if (!jaPediu()) return pedir(a, false)
        falha = SEM_PERMISSAO
        principal?.tempoMudou()
    }

    /** Toque na barra: trava a tela, atualiza tudo e, se der certo, abre a tela Previsão do tempo. */
    fun tocar(a: Activity) {
        if (atualizando) {
            // Aproveita a atualização automática em andamento.
            esperando = true
            principal?.tempoMudou()
            return
        }
        if (a.checkSelfPermission(LOCAL) == PackageManager.PERMISSION_GRANTED) return atualizar(true)
        if (!jaPediu() || a.shouldShowRequestPermissionRationale(LOCAL)) return pedir(a, true)
        // O sistema já não mostra o pedido: abre as informações do app, onde a permissão é dada.
        falha = SEM_PERMISSAO
        principal?.tempoMudou()
        try {
            a.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", a.packageName, null)))
        } catch (e: Exception) {
        }
    }

    /** Resposta ao pedido de permissão. */
    fun permissao(a: Activity, concedida: Boolean) {
        val esperar = esperarAposPermissao
        esperarAposPermissao = false
        if (concedida) return atualizar(esperar)
        falha = SEM_PERMISSAO
        principal?.tempoMudou()
        if (esperar && recente()) a.startActivity(Intent(a, Previsao::class.java))
    }

    private fun jaPediu(): Boolean = prefs?.getBoolean("pediu", false) ?: false

    private fun pedir(a: Activity, esperar: Boolean) {
        esperarAposPermissao = esperar
        prefs?.edit()?.putBoolean("pediu", true)?.apply()
        a.requestPermissions(arrayOf(LOCAL), PEDIDO)
    }

    private fun atualizar(esperar: Boolean) {
        if (esperar) esperando = true
        if (atualizando) return
        val h = fio ?: return
        atualizando = true
        principal?.tempoMudou()
        h.post { trabalhar() }
    }

    /** Fim da busca, no fio principal. */
    private fun terminar(d: Dados?, f: String?) {
        atualizando = false
        if (d != null) {
            dados = d
            falha = null
        } else {
            falha = f
        }
        val abrir = esperando
        esperando = false
        val p = principal
        p?.tempoMudou() // fecha a janela de espera
        if (abrir && p != null && p.retomada && recente()) p.startActivity(Intent(p, Previsao::class.java))
    }

    /** O texto da barra. */
    fun barra(c: Context): String {
        if (atualizando) return "Atualizando"
        falha?.let { return it }
        val d = dados ?: return "Sem previsão"
        val t = d.tempo.optJSONObject("current")?.optDouble("temperature_2m") ?: Double.NaN
        return graus(t) + " (" + horaLocal(c, d.quando) + ")"
    }

    // ----- A busca, no fio do tempo -----

    private fun trabalhar() {
        val (d, f) = try {
            Pair(buscar(), null)
        } catch (e: Falha) {
            Pair(null, e.message)
        } catch (e: Exception) {
            Pair(null, "Falha inesperada")
        }
        ui.post { terminar(d, f) }
    }

    private fun buscar(): Dados {
        val p = prefs ?: throw Falha("Falha inesperada")
        val c = app ?: throw Falha("Falha inesperada")
        val fim = SystemClock.elapsedRealtime() + PRAZO
        if (c.checkSelfPermission(LOCAL) != PackageManager.PERMISSION_GRANTED) throw Falha(SEM_PERMISSAO)
        val lm = c.getSystemService(LocationManager::class.java)
        if (!lm.isLocationEnabled) throw Falha("Localização desligada")
        val local = localizar(lm, fim) ?: throw Falha("Sem localização")

        // O nome do lugar corre ao mesmo tempo que o tempo; se falhar, fica null.
        val lugar = arrayOfNulls<String>(1)
        val travaLugar = CountDownLatch(1)
        try {
            if (!Geocoder.isPresent()) throw IOException()
            Geocoder(c, BR).getFromLocation(local.latitude, local.longitude, 1, object : Geocoder.GeocodeListener {
                override fun onGeocode(enderecos: MutableList<Address>) {
                    lugar[0] = nomeDoLugar(enderecos.firstOrNull())
                    travaLugar.countDown()
                }

                override fun onError(mensagem: String?) {
                    travaLugar.countDown()
                }
            })
        } catch (e: Exception) {
            travaLugar.countDown()
        }

        // Para o tempo, duas casas decimais: cerca de um quilômetro.
        val lat = String.format(Locale.ROOT, "%.2f", local.latitude)
        val lon = String.format(Locale.ROOT, "%.2f", local.longitude)
        val tempo = try {
            JSONObject(baixar(enderecoTempo(lat, lon, TimeZone.getDefault()), fim)).also {
                it.getJSONObject("current").getDouble("temperature_2m")
                it.getJSONObject("daily").getJSONArray("time")
            }
        } catch (e: org.json.JSONException) {
            throw Falha("Falha no Open-Meteo")
        }

        travaLugar.await(maxOf(0L, fim - SystemClock.elapsedRealtime()), TimeUnit.MILLISECONDS)
        val nome = lugar[0]
        val agora = System.currentTimeMillis()
        val e = p.edit().putLong("quando", agora).putString("tempo", tempo.toString())
        if (nome != null) e.putString("lugar", nome) else e.remove("lugar")
        e.apply()
        return Dados(agora, tempo, nome)
    }

    /** "Centro, Curitiba"; só a cidade se não houver bairro; null se não houver nenhum dos dois. */
    private fun nomeDoLugar(a: Address?): String? {
        if (a == null) return null
        val cidade = a.locality ?: a.subAdminArea
        val partes = listOfNotNull(a.subLocality, cidade).filter { it.isNotBlank() }.distinct()
        return if (partes.isEmpty()) null else partes.joinToString(", ")
    }

    /** A localização atual; se não vier a tempo, a última conhecida de menos de uma hora. */
    @SuppressLint("MissingPermission") // verificada em buscar()
    private fun localizar(lm: LocationManager, fim: Long): Location? {
        val provedores = ArrayList<String>()
        for (n in arrayOf(LocationManager.FUSED_PROVIDER, LocationManager.NETWORK_PROVIDER)) {
            if (lm.hasProvider(n) && lm.isProviderEnabled(n)) provedores.add(n)
        }
        val limite = minOf(fim, SystemClock.elapsedRealtime() + PRAZO_LOCAL)
        val direto = Executor { it.run() }
        for (n in provedores) {
            val espera = limite - SystemClock.elapsedRealtime()
            if (espera <= 0) break
            val achou = arrayOfNulls<Location>(1)
            val trava = CountDownLatch(1)
            val cancela = CancellationSignal()
            lm.getCurrentLocation(n, cancela, direto) { l ->
                achou[0] = l
                trava.countDown()
            }
            if (!trava.await(espera, TimeUnit.MILLISECONDS)) cancela.cancel()
            achou[0]?.let { return it }
        }
        for (n in provedores) {
            val l = lm.getLastKnownLocation(n) ?: continue
            val idade = (SystemClock.elapsedRealtimeNanos() - l.elapsedRealtimeNanos) / 1_000_000
            if (idade in 0 until HORA) return l
        }
        return null
    }

    private fun enderecoTempo(lat: String, lon: String, zona: TimeZone): String =
        "https://api.open-meteo.com/v1/forecast?latitude=" + lat + "&longitude=" + lon +
            "&timezone=" + URLEncoder.encode(zona.id, "UTF-8") + "&forecast_days=7" +
            "&current=temperature_2m,apparent_temperature,relative_humidity_2m,precipitation,weather_code,wind_speed_10m,wind_direction_10m" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,precipitation_sum,uv_index_max,sunrise,sunset"

    /** GET no Open-Meteo, com prazo e identificação. */
    private fun baixar(url: String, fim: Long): String {
        val resta = fim - SystemClock.elapsedRealtime()
        if (resta <= 0) throw Falha("Tempo esgotado")
        var con: HttpURLConnection? = null
        try {
            val k = URL(url).openConnection() as HttpURLConnection
            con = k
            k.connectTimeout = resta.toInt()
            k.readTimeout = resta.toInt()
            k.useCaches = false
            k.setRequestProperty("User-Agent", AGENTE)
            if (k.responseCode != 200) throw Falha("Falha no Open-Meteo")
            return k.inputStream.use { String(it.readBytes(), Charsets.UTF_8) }
        } catch (e: UnknownHostException) {
            throw Falha("Sem internet")
        } catch (e: ConnectException) {
            throw Falha("Sem internet")
        } catch (e: NoRouteToHostException) {
            throw Falha("Sem internet")
        } catch (e: SocketTimeoutException) {
            throw Falha("Tempo esgotado")
        } catch (e: IOException) {
            throw Falha("Falha no Open-Meteo")
        } finally {
            con?.disconnect()
        }
    }

    // ----- Os textos da tela Previsão do tempo -----

    /** Os itens da tela Previsão do tempo, um por informação. */
    fun itens(c: Context): ArrayList<String> {
        val l = ArrayList<String>()
        val d = dados
        falha?.let { l.add("A última tentativa de atualizar o tempo falhou: $it.") }
        if (d == null) {
            l.add("Sem previsão.")
            return l
        }
        l.add("Localização: " + (d.lugar ?: "não foi possível obter o nome do lugar") + ".")
        try {
            textosTempo(c, d.tempo, l)
        } catch (e: Exception) {
            l.add("Não foi possível ler a previsão do tempo.")
        }
        textosLua(c, System.currentTimeMillis(), l)
        val h = horaLocal(c, d.quando)
        l.add("Tempo atualizado " + prep(h) + " " + h + ".")
        l.add("Fontes: Open-Meteo, para o tempo, com dados sob a licença Creative Commons Atribuição 4.0; Google, para o nome do lugar. A lua é calculada no aparelho.")
        return l
    }

    private fun textosTempo(c: Context, t: JSONObject, l: ArrayList<String>) {
        val a = t.getJSONObject("current")
        val d = t.getJSONObject("daily")
        val zona = TimeZone.getTimeZone(t.optString("timezone", TimeZone.getDefault().id))
        l.add("Agora: " + condicao(codigo(a, "weather_code")) + ", " + graus(a.optDouble("temperature_2m")) +
            ", sensação térmica de " + graus(a.optDouble("apparent_temperature")) + ".")
        l.add("Umidade do ar: " + inteiro(a.optDouble("relative_humidity_2m")) + "%.")
        val v = a.optDouble("wind_speed_10m")
        l.add(if (v < 1) "Vento: calmo." else "Vento: " + inteiro(v) + " km/h, vindo do " + direcao(a.optDouble("wind_direction_10m")) + ".")
        l.add("Chuva agora: " + decimal(a.optDouble("precipitation")) + " mm.")

        val dias = d.getJSONArray("time")
        val cod = d.getJSONArray("weather_code")
        val max = d.getJSONArray("temperature_2m_max")
        val min = d.getJSONArray("temperature_2m_min")
        val prob = d.getJSONArray("precipitation_probability_max")
        val soma = d.getJSONArray("precipitation_sum")
        val uv = d.getJSONArray("uv_index_max")
        val nasce = d.getJSONArray("sunrise")
        val poe = d.getJSONArray("sunset")
        l.add("Hoje: " + condicao(codigo(cod, 0)) + ", mínima de " + graus(min.optDouble(0)) + " e máxima de " + graus(max.optDouble(0)) + ".")
        l.add("Chuva hoje: " + inteiro(prob.optDouble(0)) + "% de chance, " + decimal(soma.optDouble(0)) + " mm previstos.")
        l.add("Índice ultravioleta máximo hoje: " + decimal(uv.optDouble(0)) + ".")
        val n = horaTexto(c, nasce.optString(0), zona)
        val p = horaTexto(c, poe.optString(0), zona)
        if (n != null && p != null) l.add("Sol: nasce " + prep(n) + " " + n + " e se põe " + prep(p) + " " + p + ".")
        for (i in 1 until dias.length()) {
            l.add(diaTexto(dias.getString(i)) + ": " + condicao(codigo(cod, i)) + ", entre " + graus(min.optDouble(i)) + " e " +
                graus(max.optDouble(i)) + ", " + inteiro(prob.optDouble(i)) + "% de chance de chuva.")
        }
    }

    /** A lua agora: fase, iluminação e tendência; idade; distância; a próxima fase. */
    fun textosLua(c: Context, agora: Long, l: ArrayList<String>) {
        val e = Lua.em(agora)
        val tendencia = if (e.angulo < 180) "crescendo" else "diminuindo"
        l.add(fase(e.angulo) + ", " + Math.round(e.iluminacao * 100) + "% iluminada, " + tendencia + ".")
        l.add("Idade da lua: " + decimal(e.idade) + " dias.")
        l.add("Distância da lua à Terra: " + String.format(BR, "%,d", Math.round(e.distancia)) + " km.")

        val (indice, quando) = Lua.proximaFase(agora)
        // A hora da fase tem erro de poucos minutos: daí o "por volta".
        val h = android.text.format.DateFormat.getTimeFormat(c).format(Date(quando))
        val dias = diasEntre(agora, quando)
        val quandoTexto = when (dias) {
            0 -> "hoje"
            1 -> "amanhã"
            else -> "em " + dias + " dias, " + SimpleDateFormat("EEEE, d 'de' MMMM", BR).format(Date(quando))
        }
        val nomes = arrayOf("lua nova", "quarto crescente", "lua cheia", "quarto minguante")
        l.add("Próxima fase: " + nomes[indice] + " " + quandoTexto + ", por volta " + (if (prep(h) == "à") "da" else "das") + " " + h + ".")
    }

    // ----- Auxiliares -----

    private val CONDICOES = mapOf(
        0 to "Céu limpo", 1 to "Poucas nuvens", 2 to "Parcialmente nublado", 3 to "Nublado",
        45 to "Nevoeiro", 48 to "Nevoeiro com geada",
        51 to "Garoa fraca", 53 to "Garoa moderada", 55 to "Garoa forte",
        56 to "Garoa congelante fraca", 57 to "Garoa congelante forte",
        61 to "Chuva fraca", 63 to "Chuva moderada", 65 to "Chuva forte",
        66 to "Chuva congelante fraca", 67 to "Chuva congelante forte",
        71 to "Neve fraca", 73 to "Neve moderada", 75 to "Neve forte", 77 to "Grãos de neve",
        80 to "Pancadas de chuva fracas", 81 to "Pancadas de chuva moderadas", 82 to "Pancadas de chuva fortes",
        85 to "Pancadas de neve fracas", 86 to "Pancadas de neve fortes",
        95 to "Trovoada", 96 to "Trovoada com granizo fraco", 99 to "Trovoada com granizo forte",
    )

    private val DIRECOES = arrayOf("norte", "nordeste", "leste", "sudeste", "sul", "sudoeste", "oeste", "noroeste")

    private fun condicao(codigo: Int): String = CONDICOES[codigo] ?: "Condição desconhecida"

    private fun codigo(o: JSONObject, nome: String): Int = if (o.isNull(nome)) -1 else o.optInt(nome, -1)

    private fun codigo(a: JSONArray, i: Int): Int = if (a.isNull(i)) -1 else a.optInt(i, -1)

    private fun graus(v: Double): String = if (v.isNaN()) "sem dado" else Math.round(v).toString() + "°"

    private fun inteiro(v: Double): String = if (v.isNaN()) "sem dado" else Math.round(v).toString()

    private fun decimal(v: Double): String = if (v.isNaN()) "sem dado" else String.format(BR, "%.1f", v)

    private fun direcao(graus: Double): String = if (graus.isNaN()) "sem dado" else DIRECOES[(Math.round(graus / 45) % 8).toInt()]

    /** "à" para 0 e 1 hora, "às" para as demais. */
    private fun prep(hora: String): String {
        val h = hora.takeWhile { it.isDigit() }.toIntOrNull() ?: return "às"
        return if (h <= 1) "à" else "às"
    }

    /** Dias de calendário, no fuso do aparelho, entre dois instantes. */
    private fun diasEntre(de: Long, ate: Long): Int {
        fun meioDia(t: Long): Long {
            val k = Calendar.getInstance()
            k.timeInMillis = t
            k.set(Calendar.HOUR_OF_DAY, 12) // meio-dia evita erro em dia de mudança de horário
            k.set(Calendar.MINUTE, 0)
            k.set(Calendar.SECOND, 0)
            k.set(Calendar.MILLISECOND, 0)
            return k.timeInMillis
        }
        return Math.round((meioDia(ate) - meioDia(de)) / 86_400_000.0).toInt()
    }

    /** Hora no formato do aparelho, de 12 ou 24 horas. */
    private fun horaLocal(c: Context, quando: Long): String = android.text.format.DateFormat.getTimeFormat(c).format(Date(quando))

    /** "2026-12-20T05:22", na zona do Open-Meteo, vira hora no formato do aparelho. */
    private fun horaTexto(c: Context, texto: String, zona: TimeZone): String? {
        val f = SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.ROOT)
        f.timeZone = zona
        val d = try {
            f.parse(texto)
        } catch (e: Exception) {
            null
        } ?: return null
        return android.text.format.DateFormat.getTimeFormat(c).format(d)
    }

    /** "2026-12-21" vira "Segunda-feira, 21 de dezembro". */
    private fun diaTexto(texto: String): String {
        val partes = texto.split("-")
        val cal = Calendar.getInstance()
        cal.clear()
        cal.set(partes[0].toInt(), partes[1].toInt() - 1, partes[2].toInt())
        val t = SimpleDateFormat("EEEE, d 'de' MMMM", BR).format(cal.time)
        return t.replaceFirstChar { it.titlecase(BR) }
    }

    /** O nome da fase pelo ângulo: 0 lua nova, 180 lua cheia. Meio dia de folga nas fases principais. */
    private fun fase(f: Double): String {
        val folga = 6.1
        return when {
            f < folga || f > 360 - folga -> "Lua nova"
            Math.abs(f - 90) < folga -> "Quarto crescente"
            Math.abs(f - 180) < folga -> "Lua cheia"
            Math.abs(f - 270) < folga -> "Quarto minguante"
            f < 180 -> "Lua crescente"
            else -> "Lua minguante"
        }
    }
}
