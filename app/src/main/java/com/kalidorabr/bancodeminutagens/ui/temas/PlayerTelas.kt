package com.kalidorabr.bancodeminutagens.ui.temas

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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

/**
 * "Chegaram estas minutagens, está certo?": o que foi marcado no player do Legacy (TV).
 * [secoes] já vem completada pela minutagem fixa da série. [serieNoApp] false = a série
 * (ou o episódio) não está no app; aí só dá para descartar ou deixar para depois.
 */
@Composable
fun DialogoMinutagemRecebida(
    recebida: MinutagemRecebida?,
    tituloSerie: String,
    secoes: List<SecaoRecebida>,
    serieNoApp: Boolean,
    restantes: Int,
    onConfirmar: () -> Unit,
    onDescartar: () -> Unit,
    onDepois: () -> Unit
) {
    if (recebida == null) return
    val accent = MaterialTheme.colorScheme.primary
    val algumaCompleta = secoes.any { it.completa }
    Dialog(onDismissRequest = onDepois, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                Modifier
                    .padding(horizontal = 24.dp)
                    .widthIn(max = 400.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(TemaATokens.SuperficieSolida)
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
                    !serieNoApp -> "Esta série ou este episódio ainda não está no app. Adicione a série e abra o app de novo para confirmar."
                    !algumaCompleta -> "Só chegou um dos tempos e a série não tem minutagem fixa para calcular o outro. Complete no episódio."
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
                    TemaASecondaryButton("Descartar", onDescartar, Modifier.weight(1f))
                    TemaASecondaryButton(if (restantes > 1) "Depois ($restantes)" else "Depois", onDepois, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun LinhaSecaoRecebida(tipo: TipoMinutagem, secao: SecaoRecebida?) {
    val (nome, cor) = when (tipo) {
        TipoMinutagem.ABERTURA -> "Abertura" to Color(0xFF4F9CFF)
        TipoMinutagem.RECAP -> "Recap" to Color(0xFFFFBF33)
        TipoMinutagem.ENCERRAMENTO -> "Encerramento" to Color(0xFFB87AFF)
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(cor))
        Spacer(Modifier.width(10.dp))
        Text(nome, color = TemaATokens.TextWhite, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        val texto = when {
            secao == null -> "Não marcado"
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
