package mx.edu.utez.regalodevaleria.ui.screens

import android.media.MediaPlayer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import mx.edu.utez.regalodevaleria.R
import mx.edu.utez.regalodevaleria.sensors.ShakeDetector
import mx.edu.utez.regalodevaleria.ui.components.CajaDeRegaloView
import mx.edu.utez.regalodevaleria.ui.components.EtiquetaRegaloModal
import mx.edu.utez.regalodevaleria.ui.components.SorpresaAbiertaView
import kotlinx.coroutines.delay

@Composable
fun GiftAppScreen() {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    // Estados de la aplicación
    var mostrarEtiqueta by remember { mutableStateOf(true) }
    var estaAgitando by remember { mutableStateOf(false) }
    var progresoMs by remember { mutableLongStateOf(0L) }
    var estaDecayendo by remember { mutableStateOf(false) }

    val tiempoObjetivoMs = 10_000L // 10 segundos
    val regaloAbierto = progresoMs >= tiempoObjetivoMs

    // Gestión de Reproductores de Audio
    val sonidoAgitando = remember {
        MediaPlayer.create(context, R.raw.sonido_agitando).apply {
            isLooping = true // Se repite mientras se agita
        }
    }
    val sonidoApertura = remember {
        MediaPlayer.create(context, R.raw.sonido_apertura)
    }

    // Liberar recursos de audio al cerrar la pantalla
    DisposableEffect(Unit) {
        onDispose {
            sonidoAgitando.release()
            sonidoApertura.release()
        }
    }

    // Detector de movimiento (solo activo si ya se cerró la etiqueta y no se ha abierto)
    ShakeDetector { shaking ->
        estaAgitando = if (!mostrarEtiqueta && !regaloAbierto) shaking else false
    }

    // Bucle de carga (10s), háptica continua y decaimiento del progreso
    LaunchedEffect(estaAgitando, regaloAbierto, mostrarEtiqueta) {
        if (mostrarEtiqueta || regaloAbierto) {
            estaDecayendo = false
            return@LaunchedEffect
        }

        if (estaAgitando) {
            estaDecayendo = false
            if (!sonidoAgitando.isPlaying) {
                sonidoAgitando.start()
            }
            // Incrementar progreso y disparar vibración háptica cada 100ms
            while (estaAgitando && progresoMs < tiempoObjetivoMs) {
                delay(100L)
                progresoMs = (progresoMs + 100L).coerceAtMost(tiempoObjetivoMs)
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        } else {
            // Pausar audio al detenerse
            if (sonidoAgitando.isPlaying) {
                sonidoAgitando.pause()
            }

            // Lógica de decaimiento si hay progreso pendiente
            if (progresoMs > 0L) {
                delay(1_500L) // Tiempo de gracia de 1.5 segundos antes de perder progreso
                estaDecayendo = true
                while (!estaAgitando && progresoMs > 0L) {
                    delay(100L)
                    // Decae a razón de 50ms por cada 100ms (la mitad de velocidad de carga)
                    progresoMs = (progresoMs - 50L).coerceAtLeast(0L)
                }
                estaDecayendo = false
            }
        }
    }

    // Disparar sonido final y vibración fuerte al abrirse el regalo
    LaunchedEffect(regaloAbierto) {
        if (regaloAbierto) {
            estaDecayendo = false
            if (sonidoAgitando.isPlaying) {
                sonidoAgitando.pause()
            }
            sonidoAgitando.seekTo(0) // Reiniciar pista para futuros usos
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            sonidoApertura.seekTo(0)
            sonidoApertura.start()
        }
    }

    // Interfaz Principal
    Box(modifier = Modifier.fillMaxSize()) {
        if (!regaloAbierto) {
            CajaDeRegaloView(
                progreso = (progresoMs.toFloat() / tiempoObjetivoMs).coerceIn(0f, 1f),
                estaAgitando = estaAgitando,
                estaDecayendo = estaDecayendo
            )
        } else {
            SorpresaAbiertaView(
                onReiniciar = {
                    // Detener fanfarria si sigue sonando y rebobinar ambos audios
                    if (sonidoApertura.isPlaying) {
                        sonidoApertura.pause()
                    }
                    sonidoApertura.seekTo(0)
                    sonidoAgitando.seekTo(0)

                    progresoMs = 0L
                    estaAgitando = false
                    estaDecayendo = false
                    mostrarEtiqueta = true
                }
            )
        }

        // Modal de Etiqueta Inicial
        if (mostrarEtiqueta) {
            EtiquetaRegaloModal(
                de = "Valeria",
                para = "Rodrigo",
                onAceptar = { mostrarEtiqueta = false }
            )
        }
    }
}
