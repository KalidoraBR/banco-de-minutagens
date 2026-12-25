package com.kalidorabr.bancodeminutagens.data

import com.kalidorabr.bancodeminutagens.model.MinutagemRecebida
import com.kalidorabr.bancodeminutagens.model.TrechoRecebido
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Caixa de entrada do player do Legacy (TV), guardada pelo código da planilha
 * (BancoDeMinutagens.gs, seção 8). A TV manda as minutagens marcadas no player
 * com action=receber_do_player; aqui o app as lê e, depois do OK, pede para limpar.
 */
object PlayerPendentes {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .callTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    /** As minutagens esperando confirmação, ou null quando não deu para ler (sem internet, script antigo). */
    suspend fun buscar(scriptUrl: String): List<MinutagemRecebida>? = withContext(Dispatchers.IO) {
        val base = scriptUrl.trim().toHttpUrlOrNull() ?: return@withContext null
        val url = base.newBuilder().addQueryParameter("action", "pendentes_do_player").build()
        runCatching {
            client.newCall(Request.Builder().url(url).get().build()).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val json = JSONObject(resp.body?.string().orEmpty())
                if (!json.optBoolean("success", false)) return@use null
                val lista = json.optJSONArray("pendentes") ?: JSONArray()
                (0 until lista.length()).mapNotNull { i -> lista.optJSONObject(i)?.let { ler(it) } }
            }
        }.getOrNull()
    }

    /** Tira da caixa de entrada as minutagens já confirmadas ou descartadas. */
    suspend fun resolver(scriptUrl: String, chaves: List<String>): Boolean = withContext(Dispatchers.IO) {
        if (chaves.isEmpty()) return@withContext true
        val corpo = JSONObject()
            .put("action", "resolver_pendentes")
            .put("chaves", JSONArray(chaves))
            .toString()
            .toRequestBody("text/plain; charset=utf-8".toMediaType())
        runCatching {
            client.newCall(Request.Builder().url(scriptUrl.trim()).post(corpo).build()).execute().use { resp ->
                resp.isSuccessful && JSONObject(resp.body?.string().orEmpty()).optBoolean("success", false)
            }
        }.getOrDefault(false)
    }

    private fun segundos(obj: JSONObject?, campo: String): Int? {
        if (obj == null || obj.isNull(campo) || !obj.has(campo)) return null
        val n = obj.optDouble(campo, Double.NaN)
        return if (n.isNaN() || n < 0) null else n.toInt()
    }

    private fun trecho(json: JSONObject, nome: String): TrechoRecebido {
        val o = json.optJSONObject(nome)
        if (o?.optBoolean("naoPossui", false) == true) return TrechoRecebido(naoPossui = true)
        return TrechoRecebido(segundos(o, "inicio"), segundos(o, "fim"))
    }

    private fun ler(json: JSONObject): MinutagemRecebida? {
        val chave = json.optString("chave", "")
        val episodio = json.optInt("episodio", 0)
        if (chave.isBlank() || episodio <= 0) return null
        return MinutagemRecebida(
            chave = chave,
            tmdbId = json.optString("tmdbId", ""),
            imdb = json.optString("imdb", ""),
            serie = json.optString("serie", ""),
            temporada = json.optInt("temporada", 0),
            episodio = episodio,
            abertura = trecho(json, "abertura"),
            recap = trecho(json, "recap"),
            encerramento = trecho(json, "encerramento"),
            duracao = segundos(json, "duracao"),
            origem = json.optString("origem", "Legacy").ifBlank { "Legacy" },
            recebidoEm = json.optString("recebidoEm", "")
        )
    }
}
