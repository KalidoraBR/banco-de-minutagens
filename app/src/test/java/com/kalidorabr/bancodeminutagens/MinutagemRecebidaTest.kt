package com.kalidorabr.bancodeminutagens

import com.kalidorabr.bancodeminutagens.model.EpisodioItem
import com.kalidorabr.bancodeminutagens.model.EstadoMinutagem
import com.kalidorabr.bancodeminutagens.model.MinutagemRecebida
import com.kalidorabr.bancodeminutagens.model.MinutagemSecao
import com.kalidorabr.bancodeminutagens.model.MinutagensRecebidas
import com.kalidorabr.bancodeminutagens.model.SerieItem
import com.kalidorabr.bancodeminutagens.model.TemporadaItem
import com.kalidorabr.bancodeminutagens.model.TipoMinutagem
import com.kalidorabr.bancodeminutagens.model.TrechoRecebido
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Minutagens marcadas no player do Legacy (TV) chegando ao banco. */
class MinutagemRecebidaTest {
    private fun ep(n: Int) = EpisodioItem(
        id = "s1e$n", numero = n,
        minutagens = TipoMinutagem.values().map { MinutagemSecao(tipo = it) }
    )

    private fun serie(fixaAbertura: String = "") = SerieItem(
        id = "1396", titulo = "Breaking Bad", ano = 2008, generos = "Drama",
        episodiosAssistidos = 0, totalEpisodios = 2, proximoEpisodio = "", imageUrl = "",
        imdbId = "tt0903747", duracaoFixaAbertura = fixaAbertura,
        temporadas = listOf(TemporadaItem(id = "t1", numero = "1", nome = "Temporada 1", totalEpisodios = 2, episodiosConcluidos = 0, episodios = listOf(ep(1), ep(2))))
    )

    private fun recebida(
        tmdb: String = "1396", imdb: String = "", e: Int = 2,
        ab: TrechoRecebido = TrechoRecebido(), en: TrechoRecebido = TrechoRecebido(), dur: Int? = null
    ) = MinutagemRecebida(
        chave = "$tmdb:1:$e", tmdbId = tmdb, imdb = imdb, serie = "Breaking Bad", temporada = 1, episodio = e,
        abertura = ab, recap = TrechoRecebido(), encerramento = en, duracao = dur
    )

    @Test
    fun gravaAberturaCompletaNoEpisodioCerto() {
        val (novas, destino) = MinutagensRecebidas.aplicar(listOf(serie()), recebida(ab = TrechoRecebido(61, 151)), agora = 1L)!!
        assertEquals("s1e2", destino.episodio.id)
        val eps = novas[0].temporadas[0].episodios
        val ab = eps[1].minutagens.first { it.tipo == TipoMinutagem.ABERTURA }
        assertEquals(EstadoMinutagem.PREENCHIDO, ab.estado)
        assertEquals("01:01", ab.tempoInicio)
        assertEquals("02:31", ab.tempoFim)
        assertTrue(eps[1].aguardandoConcluir)
        // O que não chegou fica como estava, e o outro episódio não muda.
        assertEquals(EstadoMinutagem.PENDENTE, eps[1].minutagens.first { it.tipo == TipoMinutagem.RECAP }.estado)
        assertEquals(ep(1).minutagens, eps[0].minutagens)
        assertEquals("s1e2", novas[0].lastEditedEpisodeId)
    }

    @Test
    fun naoPossuiDoPlayerViraNaoPossuiNoEpisodio() {
        // Abertura "Não possui" (an=1) e encerramento com tempos: os dois são gravados.
        val r = recebida(ab = TrechoRecebido(naoPossui = true), en = TrechoRecebido(1290, 1380))
        val secoes = MinutagensRecebidas.secoes(r, serie("01:30"))
        assertTrue(secoes.first { it.tipo == TipoMinutagem.ABERTURA }.let { it.naoPossui && it.completa })
        val (novas, _) = MinutagensRecebidas.aplicar(listOf(serie()), r, agora = 1L)!!
        val m = novas[0].temporadas[0].episodios[1].minutagens
        val ab = m.first { it.tipo == TipoMinutagem.ABERTURA }
        assertEquals(EstadoMinutagem.NAO_POSSUI, ab.estado)
        assertTrue(ab.hasNot && ab.isFilled)
        assertEquals("", ab.tempoInicio)
        assertEquals(EstadoMinutagem.PREENCHIDO, m.first { it.tipo == TipoMinutagem.ENCERRAMENTO }.estado)
        assertEquals(EstadoMinutagem.PENDENTE, m.first { it.tipo == TipoMinutagem.RECAP }.estado)
    }

    @Test
    fun soNaoPossuiJaBastaParaSalvar() {
        val r = recebida(ab = TrechoRecebido(naoPossui = true))
        val (novas, _) = MinutagensRecebidas.aplicar(listOf(serie()), r, agora = 1L)!!
        assertEquals(EstadoMinutagem.NAO_POSSUI, novas[0].temporadas[0].episodios[1].minutagens.first { it.tipo == TipoMinutagem.ABERTURA }.estado)
    }

    @Test
    fun minutagemFixaCalculaOFim() {
        val secoes = MinutagensRecebidas.secoes(recebida(ab = TrechoRecebido(61, null)), serie("01:30"))
        assertEquals(1, secoes.size)
        assertEquals("02:31", secoes[0].fim)
        assertTrue(secoes[0].calculado && secoes[0].completa)
    }

    @Test
    fun semFixaSoUmTempoNaoSalva() {
        val secoes = MinutagensRecebidas.secoes(recebida(ab = TrechoRecebido(61, null)), serie())
        assertFalse(secoes[0].completa)
        assertNull(MinutagensRecebidas.aplicar(listOf(serie()), recebida(ab = TrechoRecebido(61, null))))
    }

    @Test
    fun encerramentoSemFimVaiAteOFimDoEpisodio() {
        val s = MinutagensRecebidas.secoes(recebida(en = TrechoRecebido(2810, null), dur = 2880), serie())
        assertEquals("46:50", s[0].inicio)
        assertEquals("48:00", s[0].fim)
        assertTrue(s[0].calculado && s[0].completa)
    }

    @Test
    fun achaPeloImdbQuandoNaoVemTmdb() {
        assertEquals("1396", MinutagensRecebidas.localizar(listOf(serie()), recebida(tmdb = "", imdb = "TT0903747"))?.serie?.id)
        assertNull(MinutagensRecebidas.localizar(listOf(serie()), recebida(tmdb = "999")))
        assertNull(MinutagensRecebidas.localizar(listOf(serie()), recebida(e = 9)))
    }

    @Test
    fun contaPendenciasPorSerie() {
        val c = MinutagensRecebidas.contagemPorSerie(listOf(serie()), listOf(recebida(e = 1), recebida(e = 2), recebida(tmdb = "999")))
        assertEquals(mapOf("1396" to 2), c)
    }

    @Test
    fun variasSugestoesDoMesmoEpisodioFicamEmOrdemDeChegada() {
        val series = listOf(serie())
        val enc = recebida(en = TrechoRecebido(1290, 1380)).copy(chave = "1396:1:2#2", recebidoEm = "2026-12-22T22:30:00.000Z")
        val ab = recebida(ab = TrechoRecebido(61, 151)).copy(chave = "1396:1:2#1", recebidoEm = "2026-12-22T22:14:00.000Z")
        val outroEp = recebida(e = 1, ab = TrechoRecebido(61, 151)).copy(chave = "1396:1:1#1")
        val doEp2 = MinutagensRecebidas.doEpisodio(series, listOf(enc, outroEp, ab), "s1e2")
        assertEquals(listOf("1396:1:2#1", "1396:1:2#2"), doEp2.map { it.chave })
        assertEquals(setOf("s1e1", "s1e2"), MinutagensRecebidas.episodiosComSugestao(series, listOf(enc, outroEp, ab)))
    }

    @Test
    fun confirmarQueCompletaOEpisodioJaConclui() {
        val r = recebida(
            ab = TrechoRecebido(61, 151), en = TrechoRecebido(1290, 1380)
        ).copy(recap = TrechoRecebido(naoPossui = true))
        val (novas, _) = MinutagensRecebidas.aplicar(listOf(serie()), r, agora = 1L, concluirSeCompleto = true)!!
        assertFalse(novas[0].temporadas[0].episodios[1].aguardandoConcluir)
        // Só uma parte: continua esperando o Concluir
        val (parcial, _) = MinutagensRecebidas.aplicar(listOf(serie()), recebida(ab = TrechoRecebido(61, 151)), agora = 1L, concluirSeCompleto = true)!!
        assertTrue(parcial[0].temporadas[0].episodios[1].aguardandoConcluir)
    }

    @Test
    fun avisaQuandoATVTrocaTempoJaMarcado() {
        val r = recebida(ab = TrechoRecebido(61, 151))
        val secoes = MinutagensRecebidas.secoes(r, serie())
        assertFalse(MinutagensRecebidas.trocaOQueJaTem(ep(2), secoes))
        val marcado = ep(2).copy(minutagens = TipoMinutagem.values().map {
            if (it == TipoMinutagem.ABERTURA) MinutagemSecao(tipo = it, estado = EstadoMinutagem.PREENCHIDO, tempoInicio = "01:00", tempoFim = "02:30")
            else MinutagemSecao(tipo = it)
        })
        assertTrue(MinutagensRecebidas.trocaOQueJaTem(marcado, secoes))
        val igual = marcado.copy(minutagens = marcado.minutagens.map {
            if (it.tipo == TipoMinutagem.ABERTURA) it.copy(tempoInicio = "01:01", tempoFim = "02:31") else it
        })
        assertFalse(MinutagensRecebidas.trocaOQueJaTem(igual, secoes))
    }

    @Test
    fun dataDeChegadaVazia() {
        assertEquals("", MinutagensRecebidas.quando(recebida()))
        assertTrue(MinutagensRecebidas.quando(recebida().copy(recebidoEm = "2026-12-22T22:14:00.000Z")).contains("às"))
    }
}
