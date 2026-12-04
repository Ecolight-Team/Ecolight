package com.example.ecolight

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ecolight.comunicacion.Resultado
import com.example.ecolight.datos.LucesRepository
import com.example.ecolight.datos.PreferenciasStorage
import com.example.ecolight.model.Evento
import com.example.ecolight.model.Habitacion
import comunicacion.MockDispositivoService
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.roundToInt

private fun formatearDuracion(totalSegundos: Long): String {
    val seguro = totalSegundos.coerceAtLeast(0L)
    val horas = seguro / 3600
    val minutos = (seguro % 3600) / 60
    val segundos = seguro % 60
    return String.format(Locale.getDefault(), "%02d:%02d:%02d", horas, minutos, segundos)
}

private fun formatearHorasMinutos(totalSegundos: Long): String {
    val seguro = totalSegundos.coerceAtLeast(0L)
    val horas = seguro / 3600
    val minutos = (seguro % 3600) / 60
    return "${horas} h ${minutos} min"
}

private fun formatearHoraEvento(timestampMs: Long): String {
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestampMs))
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            EcoLightApp()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EcoLightApp() {
    val bgBlack = Color(0xFF0A0A0F)
    val cardDark = Color(0xFF151520)
    val cardBorder = Color(0xFF252536)
    val accentPurple = Color(0xFF9D4EDD)
    val accentPink = Color(0xFFFF4D8D)
    val offGray = Color(0xFF5A5A6E)
    val greenOk = Color(0xFF22C55E)

    val gradientePrincipal = Brush.horizontalGradient(listOf(accentPink, accentPurple))

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    // Repositorio conectado a PreferenciasStorage y al Mock con los IDs actuales del repo
    val repo = remember {
        val storage = PreferenciasStorage(context)
        lateinit var r: LucesRepository
        val mock = MockDispositivoService(
            idsValidos = { r.habitaciones.value.map { it.id }.toSet() }
        )
        r = LucesRepository(
            storage = storage,
            dispositivoService = mock
        )
        r
    }

    // Estados reactivos desde el repositorio
    val habitaciones by repo.habitaciones.collectAsState()
    val historial by repo.eventos.collectAsState()
    val tarifaKwh by repo.tarifa.collectAsState()

    var pestanaActual by remember { mutableStateOf(0) } // 0: Inicio, 1: Historial, 2: Configuración
    var ldrSimulado by remember { mutableIntStateOf(35) }
    var pulsoTiempo by remember { mutableIntStateOf(0) }

    // Estados para formulario y confirmación de eliminación en Configuración
    var mostrarSheet by remember { mutableStateOf(false) }
    var habitacionEditando by remember { mutableStateOf<Habitacion?>(null) }
    var campoNombre by remember { mutableStateOf("") }
    var campoPotencia by remember { mutableStateOf("9") }
    var campoTarifa by remember { mutableStateOf("180") }
    var errorFormulario by remember { mutableStateOf<String?>(null) }
    var habitacionAEliminar by remember { mutableStateOf<Habitacion?>(null) }

    fun abrirFormulario(hab: Habitacion?) {
        habitacionEditando = hab
        campoNombre = hab?.nombre ?: ""
        campoPotencia = hab?.potenciaW?.let {
            if (it % 1.0 == 0.0) it.toInt().toString() else it.toString()
        } ?: "9"
        campoTarifa = if (tarifaKwh % 1.0 == 0.0) tarifaKwh.toInt().toString() else tarifaKwh.toString()
        errorFormulario = null
        mostrarSheet = true
    }

    // Actualiza el reloj en pantalla cada 1 segundo
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            pulsoTiempo++
        }
    }

    // Lee el nivel del LDR cada 3 segundos desde el repositorio
    LaunchedEffect(Unit) {
        while (true) {
            ldrSimulado = repo.leerLuzAmbiental()
            delay(3000L)
        }
    }

    // Lectura de pulsoTiempo para recalcular tiempos y costos en cada tick
    val tick = pulsoTiempo
    val encendidasCount = habitaciones.count { it.encendida }
    val totalSegundos = habitaciones.sumOf { repo.tiempoTotalDiaMs(it.id) / 1000L }
    val costoEstimadoClp = repo.costoTotalDia().roundToInt()

    val textoNivelAmbiental = when {
        ldrSimulado < 30 -> "$encendidasCount luces activas · Nivel ambiental bajo, iluminación recomendada"
        ldrSimulado < 70 -> "$encendidasCount luces activas · Nivel ambiental medio"
        else -> "$encendidasCount luces activas · Nivel ambiental alto, buena luz natural"
    }

    Scaffold(
        containerColor = bgBlack,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = cardDark,
                    contentColor = Color.White
                )
            }
        },
        bottomBar = {
            NavigationBar(containerColor = cardDark) {
                NavigationBarItem(
                    selected = pestanaActual == 0,
                    onClick = { pestanaActual = 0 },
                    icon = { Text("🏠", fontSize = 18.sp) },
                    label = { Text("Inicio", color = if (pestanaActual == 0) accentPink else Color.Gray) },
                    colors = NavigationBarItemDefaults.colors(indicatorColor = accentPurple.copy(alpha = 0.25f))
                )
                NavigationBarItem(
                    selected = pestanaActual == 1,
                    onClick = { pestanaActual = 1 },
                    icon = { Text("🕒", fontSize = 18.sp) },
                    label = { Text("Historial", color = if (pestanaActual == 1) accentPink else Color.Gray) },
                    colors = NavigationBarItemDefaults.colors(indicatorColor = accentPurple.copy(alpha = 0.25f))
                )
                NavigationBarItem(
                    selected = pestanaActual == 2,
                    onClick = { pestanaActual = 2 },
                    icon = { Text("⚙️", fontSize = 18.sp) },
                    label = { Text("Configuración", color = if (pestanaActual == 2) accentPink else Color.Gray) },
                    colors = NavigationBarItemDefaults.colors(indicatorColor = accentPurple.copy(alpha = 0.25f))
                )
            }
        },
        floatingActionButton = {
            if (pestanaActual == 2) {
                FloatingActionButton(
                    onClick = { abrirFormulario(null) },
                    containerColor = accentPink,
                    contentColor = Color.White
                ) {
                    Text("+", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (pestanaActual) {
                // 1. INICIO
                0 -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(gradientePrincipal),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("💡", fontSize = 18.sp)
                                }
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "EcoLight",
                                        color = Color.White,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Tu hogar, bajo control",
                                        color = Color.Gray,
                                        fontSize = 11.sp
                                    )
                                }
                            }

                            Surface(
                                color = accentPink.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier.border(
                                    1.dp,
                                    accentPink.copy(alpha = 0.35f),
                                    RoundedCornerShape(20.dp)
                                )
                            ) {
                                Text(
                                    text = if (encendidasCount == 1) "1 luz encendida" else "$encendidasCount luces encendidas",
                                    color = accentPink,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        Card(
                            colors = CardDefaults.cardColors(containerColor = cardDark),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "LUZ AMBIENTAL",
                                        color = Color.Gray,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp
                                    )
                                    Row(verticalAlignment = Alignment.Bottom) {
                                        Text(
                                            text = "$ldrSimulado%",
                                            color = Color.White,
                                            fontSize = 24.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "LDR simulado",
                                            color = Color.Gray,
                                            fontSize = 11.sp,
                                            modifier = Modifier.padding(bottom = 3.dp)
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier.size(48.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        drawArc(
                                            color = cardBorder,
                                            startAngle = 0f,
                                            sweepAngle = 360f,
                                            useCenter = false,
                                            style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                                        )
                                        drawArc(
                                            brush = Brush.sweepGradient(listOf(accentPurple, accentPink)),
                                            startAngle = -90f,
                                            sweepAngle = (ldrSimulado.coerceIn(0, 100) / 100f) * 360f,
                                            useCenter = false,
                                            style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                                        )
                                    }
                                    Text("🌙", fontSize = 14.sp)
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        Surface(
                            color = greenOk.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, greenOk.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(greenOk)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = textoNivelAmbiental,
                                    color = Color(0xFFD1FAE5),
                                    fontSize = 11.sp
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Habitaciones",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "$encendidasCount de ${habitaciones.size} activas",
                                color = Color.Gray,
                                fontSize = 11.sp
                            )
                        }

                        Spacer(Modifier.height(8.dp))

                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(habitaciones, key = { it.id }) { hab ->
                                val segundosDesdeEncendido = remember(pulsoTiempo, hab) { repo.tiempoDesdeEncendidoMs(hab.id) / 1000L }

                                Card(
                                    colors = CardDefaults.cardColors(containerColor = cardDark),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(
                                            width = 1.dp,
                                            color = if (hab.encendida) accentPink.copy(alpha = 0.45f) else cardBorder,
                                            shape = RoundedCornerShape(16.dp)
                                        )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(
                                                modifier = Modifier
                                                    .size(40.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(
                                                        if (hab.encendida) accentPink.copy(alpha = 0.2f)
                                                        else Color(0xFF1F1F2E)
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "💡",
                                                    fontSize = 18.sp,
                                                    color = if (hab.encendida) accentPink else offGray
                                                )
                                            }
                                            Spacer(Modifier.width(12.dp))
                                            Column {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(
                                                        text = hab.nombre,
                                                        color = Color.White,
                                                        fontSize = 15.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    if (hab.encendida) {
                                                        Spacer(Modifier.width(6.dp))
                                                        Box(
                                                            modifier = Modifier
                                                                .size(6.dp)
                                                                .clip(CircleShape)
                                                                .background(accentPink)
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = if (hab.encendida) {
                                                        "Encendida hace ${formatearDuracion(segundosDesdeEncendido)}"
                                                    } else {
                                                        "Apagada"
                                                    },
                                                    color = if (hab.encendida) accentPink else Color.Gray,
                                                    fontSize = 12.sp
                                                )
                                            }
                                        }

                                        Switch(
                                            checked = hab.encendida,
                                            onCheckedChange = { encender ->
                                                coroutineScope.launch {
                                                    val res = repo.cambiarLuz(hab.id, encender)
                                                    if (res is Resultado.Error) {
                                                        snackbarHostState.showSnackbar(res.mensaje.ifBlank { "El dispositivo no responde, intenta de nuevo" })
                                                    }
                                                }
                                            },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = Color.White,
                                                checkedTrackColor = accentPurple,
                                                uncheckedThumbColor = Color.LightGray,
                                                uncheckedTrackColor = offGray.copy(alpha = 0.4f)
                                            )
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        Button(
                            onClick = {
                                coroutineScope.launch {
                                    val res = repo.activarModoSalida()
                                    if (res is Resultado.Ok) {
                                        snackbarHostState.showSnackbar("Todas las luces apagadas")
                                    } else if (res is Resultado.Error) {
                                        snackbarHostState.showSnackbar(res.mensaje.ifBlank {"El dispositivo no responde, intenta de nuevo"})
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                            contentPadding = PaddingValues(),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(gradientePrincipal)
                        ) {
                            Text(
                                text = "🚪  Modo Salida",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(Modifier.height(4.dp))

                        Text(
                            text = "Modo simulación — sin dispositivo conectado",
                            color = Color.Gray,
                            fontSize = 11.sp,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        )
                    }
                }

                // 2. HISTORIAL
                1 -> {
                    val tiemposDia = habitaciones.associate { hab ->
                        hab.id to (repo.tiempoTotalDiaMs(hab.id) / 1000L)
                    }
                    val maxSegHab = (tiemposDia.values.maxOrNull() ?: 1L).coerceAtLeast(1L)

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Text(
                                text = "Historial y Consumo",
                                color = Color.White,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = cardDark),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        text = "Tiempo total encendido y costo estimado",
                                        color = Color.Gray,
                                        fontSize = 12.sp
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "${formatearHorasMinutos(totalSegundos)} · $$costoEstimadoClp CLP",
                                        color = accentPink,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = cardDark),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Horas por habitación",
                                        color = Color.White,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    habitaciones.forEach { hab ->
                                        val segHab = tiemposDia[hab.id] ?: 0L
                                        val proporcion = (segHab.toFloat() / maxSegHab.toFloat()).coerceIn(0.04f, 1f)
                                        Column {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(hab.nombre, color = Color.White, fontSize = 13.sp)
                                                Text(
                                                    formatearHorasMinutos(segHab),
                                                    color = Color.Gray,
                                                    fontSize = 13.sp
                                                )
                                            }
                                            Spacer(Modifier.height(4.dp))
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(10.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(bgBlack)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth(proporcion)
                                                        .fillMaxHeight()
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(gradientePrincipal)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Text(
                                text = "Eventos recientes",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        items(historial) { ev ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = cardDark),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                            ) {
                                Text(
                                    text = "${formatearHoraEvento(ev.hora)} · ${ev.nombreHabitacion} · ${ev.accion}",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }
                }

                // 3. CONFIGURACIÓN
                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Configuración",
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Card(
                            colors = CardDefaults.cardColors(containerColor = cardDark),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Tarifa eléctrica actual", color = Color.Gray, fontSize = 12.sp)
                                Text(
                                    text = "$${tarifaKwh.roundToInt()} CLP / kWh",
                                    color = accentPink,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                OutlinedTextField(
                                    value = campoTarifa,
                                    onValueChange = {
                                        campoTarifa = it
                                        errorFormulario = null
                                    },
                                    label = { Text("Nueva tarifa (CLP/kWh)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color.White,
                                        focusedLabelColor = accentPink,
                                        unfocusedLabelColor = Color.LightGray,
                                        cursorColor = accentPink,
                                        focusedBorderColor = accentPink,
                                        unfocusedBorderColor = Color.Gray
                                    )
                                )


                                Button(
                                    onClick = {
                                        val valor = campoTarifa.replace(",", ".").toDoubleOrNull() ?: 0.0
                                        when (val res = repo.actualizarTarifa(valor)) {
                                            is Resultado.Ok -> {
                                                errorFormulario = null
                                                coroutineScope.launch {
                                                    snackbarHostState.showSnackbar(res.mensaje)
                                                }
                                            }
                                            is Resultado.Error -> {
                                                errorFormulario = res.mensaje
                                            }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = accentPurple),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Guardar tarifa", color = Color.White)
                                }
                            }
                        }

                        if (errorFormulario != null) {
                            Text(
                                text = errorFormulario!!,
                                color = accentPink,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(habitaciones, key = { it.id }) { hab ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = cardDark),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column {
                                            Text(hab.nombre, color = Color.White, fontWeight = FontWeight.Bold)
                                            Text("${hab.potenciaW} W", color = Color.Gray, fontSize = 12.sp)
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            TextButton(onClick = { abrirFormulario(hab) }) {
                                                Text("Editar", color = accentPurple)
                                            }
                                            TextButton(onClick = { habitacionAEliminar = hab }) {
                                                Text("Eliminar", color = accentPink)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Confirmación "¿Seguro?" antes de eliminar una habitación
            habitacionAEliminar?.let { habObjetivo ->
                AlertDialog(
                    onDismissRequest = { habitacionAEliminar = null },
                    containerColor = cardDark,
                    title = { Text("¿Seguro?", color = Color.White, fontWeight = FontWeight.Bold) },
                    text = {
                        Text(
                            "¿Deseas eliminar \"${habObjetivo.nombre}\"?",
                            color = Color.LightGray
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                val res = repo.eliminarHabitacion(habObjetivo.id)
                                habitacionAEliminar = null
                                val textoMensaje = when (res) {
                                    is Resultado.Ok -> res.mensaje
                                    is Resultado.Error -> res.mensaje
                                }
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(textoMensaje)
                                }
                            }
                        ) {
                            Text("Sí, eliminar", color = accentPink, fontWeight = FontWeight.Bold)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { habitacionAEliminar = null }) {
                            Text("Cancelar", color = Color.Gray)
                        }
                    }
                )
            }

            // Modal para agregar o editar habitación con validación DATOS_INVALIDOS
            if (mostrarSheet) {
                AlertDialog(
                    onDismissRequest = { mostrarSheet = false },
                    containerColor = cardDark,
                    title = {
                        Text(
                            text = if (habitacionEditando == null) "Nueva habitación" else "Editar habitación",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = campoNombre,
                                onValueChange = {
                                    campoNombre = it
                                    errorFormulario = null
                                },
                                label = { Text("Nombre") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedLabelColor = accentPink,
                                    unfocusedLabelColor = Color.LightGray,
                                    cursorColor = accentPink,
                                    focusedBorderColor = accentPink,
                                    unfocusedBorderColor = Color.Gray
                                )
                            )
                            OutlinedTextField(
                                value = campoPotencia,
                                onValueChange = {
                                    campoPotencia = it
                                    errorFormulario = null
                                },
                                label = { Text("Potencia (W)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedLabelColor = accentPink,
                                    unfocusedLabelColor = Color.LightGray,
                                    cursorColor = accentPink,
                                    focusedBorderColor = accentPink,
                                    unfocusedBorderColor = Color.Gray
                                )
                            )
                            if (errorFormulario != null) {
                                Text(
                                    text = errorFormulario!!,
                                    color = accentPink,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                val potencia = campoPotencia.replace(",", ".").toDoubleOrNull() ?: 0.0
                                val editando = habitacionEditando
                                val res = if (editando == null) {
                                    repo.agregarHabitacion(campoNombre, potencia)
                                } else {
                                    repo.editarHabitacion(editando.id, campoNombre, potencia)
                                }
                                when (res) {
                                    is Resultado.Ok -> {
                                        errorFormulario = null
                                        mostrarSheet = false
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar(res.mensaje)
                                        }
                                    }
                                    is Resultado.Error -> {
                                        errorFormulario = res.mensaje
                                    }
                                }
                            }
                        ) {
                            Text("Guardar", color = accentPink, fontWeight = FontWeight.Bold)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { mostrarSheet = false }) {
                            Text("Cancelar", color = Color.Gray)
                        }
                    }
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun EcoLightAppPreview() {
    EcoLightApp()
}