package com.kalidorabr.bancodeminutagens.ui.temas

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.shadow
import com.kalidorabr.bancodeminutagens.ui.temaa.vidroTemaA
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.offset
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kalidorabr.bancodeminutagens.model.MinutagemRecebida
import com.kalidorabr.bancodeminutagens.model.SecaoRecebida
import com.kalidorabr.bancodeminutagens.model.TipoMinutagem
import com.kalidorabr.bancodeminutagens.ui.temaa.TemaATokens
import com.kalidorabr.bancodeminutagens.ui.temaa.components.TemaAPrimaryButton
import com.kalidorabr.bancodeminutagens.ui.temaa.components.TemaASecondaryButton

/** Quantas minutagens do player do Legacy esperam em cada série (id da série -> quantidade). */
val LocalPendentesLegacy = compositionLocalOf { emptyMap<String, Int>() }

internal val CorLegacy = Color(0xFF4F9CFF)

/** Selo discreto no cartão da série, na lista: há minutagens do Legacy para conferir. */
@Composable
fun SeloPendentesLegacy(quantidade: Int, modifier: Modifier = Modifier) {
    if (quantidade <= 0) return
    Row(
        modifier.clip(RoundedCornerShape(50)).background(CorLegacy).padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Outlined.Timer, null, tint = Color.White, modifier = Modifier.size(13.dp))
        Spacer(Modifier.width(4.dp))
        Text("$quantidade", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
    }
}

/**
 * Na página da série: uma linha só, avisando quantos episódios têm sugestão da TV.
 * Tocar abre o primeiro deles (a sugestão fica dentro do episódio).
 */
@Composable
fun CartaoPendentesLegacy(
    episodios: Int,
    onAbrir: () -> Unit,
    modifier: Modifier = Modifier,
    /** A página tem o botão (ou a barra) Continuar no rodapé: a linha fica logo acima dele. */
    acimaDoBotao: Boolean = false
) {
    if (episodios <= 0) return
    // Com um pop-up de baixo aberto (status, identificadores...), a linha sai da frente
    if (com.kalidorabr.bancodeminutagens.ui.temaa.components.SheetsAbertos.quantos > 0) return
    val forma = RoundedCornerShape(50)
    Row(
        modifier
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = if (acimaDoBotao) 92.dp else 16.dp)
            .widthIn(max = 480.dp)
            .fillMaxWidth()
            .shadow(10.dp, forma)
            .clip(forma)
            .background(TemaATokens.SuperficieSolida)
            .background(CorLegacy.copy(alpha = 0.12f))
            .border(1.dp, CorLegacy.copy(alpha = 0.6f), forma)
            .clickable(onClick = onAbrir)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Outlined.Timer, null, tint = CorLegacy, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            if (episodios == 1) "1 episódio com sugestão da TV" else "$episodios episódios com sugestão da TV",
            color = TemaATokens.TextWhite, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
        )
        Text("Abrir", color = CorLegacy, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Icon(Icons.Filled.ChevronRight, null, tint = CorLegacy, modifier = Modifier.size(18.dp))
    }
}

/** Uma sugestão da TV pronta para mostrar no episódio. */
data class SugestaoTvUi(
    val chave: String,
    val quando: String,
    val origem: String,
    val secoes: List<SecaoRecebida>,
    /** Vermelho: o que impede ou limita o uso. */
    val aviso: String?,
    val podeUsar: Boolean,
    /** Vai trocar uma seção que o episódio já tem. */
    val trocaDados: Boolean
)

/** O que impede ou limita o uso da sugestão (null = tudo certo). */
fun avisoSugestaoTv(secoes: List<SecaoRecebida>, serieNoApp: Boolean): String? = when {
    !serieNoApp -> "Este episódio ainda não está no app. Atualize a série pelo TMDB e confira de novo."
    secoes.none { it.completa } -> "Só chegou um dos tempos e a série não tem minutagem fixa para calcular o outro. Toque em Editar para completar no episódio."
    secoes.any { !it.completa } -> "O que está incompleto não será salvo."
    else -> null
}

/**
 * Dentro do episódio, logo abaixo das seções: a sugestão que veio da TV, com Usar, Editar e
 * Descartar. Mais de uma para o mesmo episódio (a abertura num envio, o encerramento em
 * outro) ficam empilhadas: resolve a de cima e a próxima aparece.
 */
@Composable
fun CartaoSugestaoTvEpisodio(
    sugestoes: List<SugestaoTvUi>,
    onUsar: (String) -> Unit,
    onEditar: (String) -> Unit,
    onDescartar: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (sugestoes.isEmpty()) return
    val forma = RoundedCornerShape(22.dp)
    val camadas = (sugestoes.size - 1).coerceAtMost(2)
    Box(modifier.fillMaxWidth().padding(bottom = (10 * camadas).dp)) {
        // As de baixo aparecem como folhas atrás da primeira
        for (i in camadas downTo 1) {
            Box(
                Modifier
                    .matchParentSize()
                    .padding(horizontal = (12 * i).dp)
                    .offset(y = (10 * i).dp)
                    .clip(forma)
                    .background(TemaATokens.SuperficieSolida)
                    .background(CorLegacy.copy(alpha = 0.22f - 0.06f * i))
                    .border(1.dp, CorLegacy.copy(alpha = 0.75f - 0.2f * i), forma)
            )
        }
        androidx.compose.animation.AnimatedContent(
            targetState = sugestoes.first().chave,
            transitionSpec = {
                (androidx.compose.animation.fadeIn() + androidx.compose.animation.slideInVertically { it / 6 }) togetherWith
                    androidx.compose.animation.fadeOut()
            },
            label = "sugestaoTv"
        ) { chave ->
            val s = sugestoes.firstOrNull { it.chave == chave } ?: return@AnimatedContent
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(forma)
                    .background(TemaATokens.SuperficieSolida)
                    .background(CorLegacy.copy(alpha = 0.08f))
                    .border(1.5.dp, CorLegacy, forma)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(36.dp).clip(CircleShape).background(CorLegacy),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Outlined.Timer, null, tint = Color.White, modifier = Modifier.size(20.dp)) }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Veio da TV", color = TemaATokens.TextWhite, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                        Text(
                            listOfNotNull(s.origem.takeIf { it.isNotBlank() }, s.quando.takeIf { it.isNotBlank() }).joinToString(" · "),
                            color = TemaATokens.TextGray, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (sugestoes.size > 1) {
                        Text(
                            "1 de ${sugestoes.size}",
                            color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.clip(RoundedCornerShape(50)).background(CorLegacy).padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(TemaATokens.DarkBackground)
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                ) {
                    TipoMinutagem.values().forEach { tipo -> LinhaSecaoRecebida(tipo, s.secoes.firstOrNull { it.tipo == tipo }) }
                }
                s.aviso?.let {
                    Text(
                        it, color = TemaATokens.ErroTexto, fontSize = 13.sp, lineHeight = 18.sp,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(TemaATokens.ErroFundo).padding(12.dp)
                    )
                }
                if (s.trocaDados && s.podeUsar) {
                    Text(
                        "Este episódio já tem tempos marcados: usar a sugestão troca o que for diferente.",
                        color = TemaATokens.TextGray, fontSize = 12.sp, lineHeight = 17.sp
                    )
                }
                if (s.podeUsar) {
                    TemaAPrimaryButton(
                        if (s.trocaDados) "Trocar pelos tempos da TV" else "Usar estes tempos",
                        onClick = { onUsar(s.chave) }, modifier = Modifier.fillMaxWidth(), color = CorLegacy
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TemaASecondaryButton("Editar", { onEditar(s.chave) }, Modifier.weight(1f))
                    TemaASecondaryButton("Descartar", { onDescartar(s.chave) }, Modifier.weight(1f))
                }
            }
        }
    }
}

/**
 * "Chegaram estas minutagens, está certo?": o que foi marcado no player do Legacy (TV).
 * [secoes] já vem completada pela minutagem fixa da série. [serieNoApp] false = o episódio
 * não está no app; aí só dá para descartar.
 * Confirmar grava e sincroniza; Editar grava no episódio e abre o episódio para ajustar.
 */
@Composable
fun DialogoMinutagemRecebida(
    recebida: MinutagemRecebida?,
    tituloSerie: String,
    secoes: List<SecaoRecebida>,
    serieNoApp: Boolean,
    onConfirmar: () -> Unit,
    onEditar: () -> Unit,
    onDescartar: () -> Unit,
    onFechar: () -> Unit
) {
    if (recebida == null) return
    val accent = MaterialTheme.colorScheme.primary
    val algumaCompleta = secoes.any { it.completa }
    Dialog(onDismissRequest = onFechar, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                Modifier
                    .padding(horizontal = 24.dp)
                    .widthIn(max = 400.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(TemaATokens.SuperficieSolida)
                    .vidroTemaA(RoundedCornerShape(28.dp))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(48.dp).clip(CircleShape).background(accent.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Outlined.Timer, null, tint = accent, modifier = Modifier.size(26.dp)) }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "Chegaram minutagens do ${recebida.origem}",
                            color = TemaATokens.TextWhite, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            "$tituloSerie · T${recebida.temporada}E${recebida.episodio}",
                            color = TemaATokens.TextGray, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(TemaATokens.DarkBackground)
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    TipoMinutagem.values().forEach { tipo -> LinhaSecaoRecebida(tipo, secoes.firstOrNull { it.tipo == tipo }) }
                }

                val aviso = when {
                    !serieNoApp -> "Este episódio ainda não está no app. Atualize a série pelo TMDB e confira de novo."
                    !algumaCompleta -> "Só chegou um dos tempos e a série não tem minutagem fixa para calcular o outro. Toque em Editar para completar no episódio."
                    secoes.any { !it.completa } -> "O que está incompleto não será salvo."
                    else -> null
                }
                aviso?.let {
                    Text(
                        it, color = TemaATokens.ErroTexto, fontSize = 13.sp, lineHeight = 18.sp,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(TemaATokens.ErroFundo).padding(12.dp)
                    )
                }

                if (serieNoApp && algumaCompleta) {
                    Text(
                        "Está certo? Ao confirmar, vai para o episódio, para a planilha e para o IntroDB (se estiver ligado).",
                        color = TemaATokens.TextGray, fontSize = 13.sp, lineHeight = 18.sp
                    )
                    TemaAPrimaryButton("Confirmar", onClick = onConfirmar, modifier = Modifier.fillMaxWidth())
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (serieNoApp) TemaASecondaryButton("Editar", onEditar, Modifier.weight(1f))
                    TemaASecondaryButton("Descartar", onDescartar, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun LinhaSecaoRecebida(tipo: TipoMinutagem, secao: SecaoRecebida?) {
    val nome = when (tipo) {
        TipoMinutagem.ABERTURA -> "Abertura"
        TipoMinutagem.RECAP -> "Recap"
        TipoMinutagem.ENCERRAMENTO -> "Encerramento"
    }
    val cor = com.kalidorabr.bancodeminutagens.ui.temaa.corSecaoTemaA(tipo)
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(cor))
        Spacer(Modifier.width(10.dp))
        Text(nome, color = TemaATokens.TextWhite, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        val texto = when {
            secao == null -> "Não veio"
            secao.naoPossui -> "Não possui"
            else -> "${secao.inicio.ifBlank { "?" }} – ${secao.fim.ifBlank { "?" }}"
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                texto,
                color = if (secao == null) TemaATokens.TextMuted else TemaATokens.TextWhite,
                fontSize = 14.sp, fontWeight = FontWeight.SemiBold, fontFamily = TemaATokens.FontMono
            )
            if (secao?.calculado == true) Text("calculado", color = TemaATokens.TextGray, fontSize = 11.sp)
            if (secao != null && !secao.completa) Text("incompleto", color = TemaATokens.ErroTexto, fontSize = 11.sp)
        }
    }
}
