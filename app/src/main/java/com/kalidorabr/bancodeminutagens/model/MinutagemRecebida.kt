package com.kalidorabr.bancodeminutagens.model

/**
 * Minutagens marcadas no player do Legacy (TV) que chegaram pela planilha e
 * esperam o OK no app. Os tempos vêm em segundos; null = não marcado.
 */
data class TrechoRecebido(
    val inicio: Int? = null,
    val fim: Int? = null,
    /** O player marcou que o episódio não tem esta seção (botão "Não possui"). */
    val naoPossui: Boolean = false
) {
    val vazio: Boolean get() = !naoPossui && inicio == null && fim == null
}

data class MinutagemRecebida(
    /** Identifica o episódio na caixa de entrada da planilha (para limpar depois do OK). */
    val chave: String,
    val tmdbId: String,
    val imdb: String,
    val serie: String,
    val temporada: Int,
    val episodio: Int,
    val abertura: TrechoRecebido,
    val recap: TrechoRecebido,
    val encerramento: TrechoRecebido,
    /** Duração do episódio na TV, em segundos (null = desconhecida). */
    val duracao: Int? = null,
    val origem: String = "Legacy",
    /** Quando chegou na planilha (ISO, UTC); vazio nas mais antigas. */
    val recebidoEm: String = ""
) {
    fun trecho(tipo: TipoMinutagem): TrechoRecebido = when (tipo) {
        TipoMinutagem.ABERTURA -> abertura
        TipoMinutagem.RECAP -> recap
        TipoMinutagem.ENCERRAMENTO -> encerramento
    }
}

/** Uma seção como vai ficar no episódio, para mostrar no "está certo?". */
data class SecaoRecebida(
    val tipo: TipoMinutagem,
    val inicio: String,
    val fim: String,
    /** O fim (ou o início) foi calculado pela minutagem fixa da série ou pelo fim do episódio. */
    val calculado: Boolean,
    /** false = só um dos tempos chegou e não deu para calcular o outro: não é salva. */
    val completa: Boolean,
    /** O episódio não tem esta seção: é gravada como "Não possui". */
    val naoPossui: Boolean = false
)

data class DestinoRecebido(val serie: SerieItem, val temporada: TemporadaItem, val episodio: EpisodioItem)

object MinutagensRecebidas {

    /** A série pelo TMDB (o id das séries do app) ou, na falta, pelo IMDb. */
    fun serieDe(series: List<SerieItem>, r: MinutagemRecebida): SerieItem? {
        val ativas = series.filter { !it.isDeleted }
        return ativas.firstOrNull { r.tmdbId.isNotBlank() && it.id.trim() == r.tmdbId.trim() }
            ?: ativas.firstOrNull { r.imdb.isNotBlank() && it.imdbId.equals(r.imdb, ignoreCase = true) }
    }

    /**
     * As sugestões da TV para um episódio do app, da mais antiga para a mais nova
     * (a TV pode mandar a abertura num envio e o encerramento em outro).
     */
    fun doEpisodio(series: List<SerieItem>, pendentes: List<MinutagemRecebida>, episodioId: String): List<MinutagemRecebida> =
        pendentes.filter { localizar(series, it)?.episodio?.id == episodioId }.sortedBy { it.recebidoEm }

    /** Os episódios (ids) que têm sugestão da TV esperando. */
    fun episodiosComSugestao(series: List<SerieItem>, pendentes: List<MinutagemRecebida>): Set<String> =
        pendentes.mapNotNull { localizar(series, it)?.episodio?.id }.toSet()

    /** "22/12 às 22:14" no horário do celular; vazio quando a data não veio. */
    fun quando(r: MinutagemRecebida): String {
        if (r.recebidoEm.isBlank()) return ""
        return runCatching {
            val instante = java.time.Instant.parse(r.recebidoEm)
            java.time.format.DateTimeFormatter.ofPattern("dd/MM 'às' HH:mm")
                .withZone(java.time.ZoneId.systemDefault()).format(instante)
        }.getOrDefault("")
    }

    /** Usar a sugestão vai trocar uma seção que o episódio já tem, com outro tempo. */
    fun trocaOQueJaTem(episodio: EpisodioItem, secoes: List<SecaoRecebida>): Boolean =
        secoes.filter { it.completa }.any { nova ->
            val atual = episodio.minutagens.firstOrNull { it.tipo == nova.tipo } ?: return@any false
            when (atual.estado) {
                EstadoMinutagem.PENDENTE -> false
                EstadoMinutagem.NAO_POSSUI -> !nova.naoPossui
                else -> nova.naoPossui || atual.tempoInicio != nova.inicio || atual.tempoFim != nova.fim
            }
        }

    /** Quantas minutagens do player esperam em cada série (id da série -> quantidade). */
    fun contagemPorSerie(series: List<SerieItem>, pendentes: List<MinutagemRecebida>): Map<String, Int> =
        pendentes.mapNotNull { serieDe(series, it)?.id }.groupingBy { it }.eachCount()

    /** A série, depois a temporada e o episódio. */
    fun localizar(series: List<SerieItem>, r: MinutagemRecebida): DestinoRecebido? {
        val serie = serieDe(series, r) ?: return null
        val temporada = serie.temporadas.firstOrNull { SerieProgressoUtils.numeroTemporada(it.numero) == r.temporada }
            ?: return null
        val episodio = temporada.episodios.firstOrNull { it.numero == r.episodio } ?: return null
        return DestinoRecebido(serie, temporada, episodio)
    }

    private fun duracaoFixa(serie: SerieItem?, tipo: TipoMinutagem): Int? {
        val texto = when (tipo) {
            TipoMinutagem.ABERTURA -> serie?.duracaoFixaAbertura
            TipoMinutagem.RECAP -> serie?.duracaoFixaRecap
            TipoMinutagem.ENCERRAMENTO -> serie?.duracaoFixaEncerramento
        }.orEmpty()
        val seg = MinutagemSecao.parseMmSsToSeconds(texto.trim()) ?: return null
        return if (seg > 0) seg else null
    }

    /**
     * As seções que chegaram, já completadas: com a minutagem fixa da série, o tempo que falta
     * é calculado; o encerramento sem fim vai até o fim do episódio quando a TV mandou a duração.
     */
    fun secoes(r: MinutagemRecebida, serie: SerieItem?): List<SecaoRecebida> =
        TipoMinutagem.values().mapNotNull { tipo ->
            val t = r.trecho(tipo)
            if (t.vazio) return@mapNotNull null
            if (t.naoPossui) return@mapNotNull SecaoRecebida(tipo, "", "", calculado = false, completa = true, naoPossui = true)
            val fixa = duracaoFixa(serie, tipo)
            var ini = t.inicio
            var fim = t.fim
            var calculado = false
            if (ini != null && fim == null) {
                when {
                    fixa != null -> { fim = ini + fixa; calculado = true }
                    tipo == TipoMinutagem.ENCERRAMENTO && r.duracao != null && r.duracao > ini -> { fim = r.duracao; calculado = true }
                }
            } else if (ini == null && fim != null && fixa != null && fim - fixa >= 0) {
                ini = fim - fixa
                calculado = true
            }
            val completa = ini != null && fim != null && fim >= ini
            SecaoRecebida(
                tipo = tipo,
                inicio = ini?.let { MinutagemSecao.formatSecondsToMmSs(it) }.orEmpty(),
                fim = fim?.let { MinutagemSecao.formatSecondsToMmSs(it) }.orEmpty(),
                calculado = calculado,
                completa = completa
            )
        }

    /**
     * A lista de séries com as seções completas gravadas no episódio. Seções que não chegaram
     * ficam como estavam. null = a série, a temporada ou o episódio não está no app, ou nada
     * chegou completo.
     */
    fun aplicar(
        series: List<SerieItem>, r: MinutagemRecebida, agora: Long = System.currentTimeMillis(),
        /** Confirmado pelo usuário: se o episódio ficar com as 3 seções, já conta como concluído. */
        concluirSeCompleto: Boolean = false
    ): Pair<List<SerieItem>, DestinoRecebido>? {
        val destino = localizar(series, r) ?: return null
        val completas = secoes(r, destino.serie).filter { it.completa }
        if (completas.isEmpty()) return null
        val novas = series.map { serie ->
            if (serie.id != destino.serie.id) serie else {
                val atualizada = serie.copy(
                    lastEditedEpisodeId = destino.episodio.id,
                    lastUpdatedAt = agora,
                    temporadas = serie.temporadas.map { temp ->
                        if (temp.id != destino.temporada.id) temp else temp.copy(episodios = temp.episodios.map { ep ->
                            if (ep.id != destino.episodio.id) ep else {
                                val minutagens = mesclar(ep.minutagens, completas)
                                val completo = minutagens.all { it.estado != EstadoMinutagem.PENDENTE }
                                // como uma edição no app: só o Concluir finaliza o episódio,
                                // a não ser que ele tenha confirmado e o episódio ficou completo
                                ep.copy(minutagens = minutagens, aguardandoConcluir = !(concluirSeCompleto && completo))
                            }
                        })
                    }
                )
                SerieProgressoUtils.recalcularProgressoSerie(atualizada)
            }
        }
        return novas to destino
    }

    private fun mesclar(atuais: List<MinutagemSecao>, novas: List<SecaoRecebida>): List<MinutagemSecao> =
        TipoMinutagem.values().map { tipo ->
            val nova = novas.firstOrNull { it.tipo == tipo }
            val atual = atuais.firstOrNull { it.tipo == tipo } ?: MinutagemSecao(tipo = tipo)
            when {
                nova == null -> atual
                // igual ao "Não possui" marcado no episódio
                nova.naoPossui -> MinutagemSecao(
                    tipo = tipo, estado = EstadoMinutagem.NAO_POSSUI, tempoInicio = "", tempoFim = "",
                    isFilled = true, hasNot = true, confirmadaIndividualmente = true
                )
                else -> MinutagemSecao(tipo = tipo, estado = EstadoMinutagem.PREENCHIDO, tempoInicio = nova.inicio, tempoFim = nova.fim)
            }
        }
}
