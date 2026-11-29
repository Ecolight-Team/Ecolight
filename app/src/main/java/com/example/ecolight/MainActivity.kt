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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.roundToInt

data class Habitacion(
    val id: Int,
    val nombre: String,
    val potenciaWatts: Double = 9.0,
    val encendida: Boolean = false,
    val segundosAcumulados: Long = 0L
)

data class EventoHistorial(
    val hora: String,
    val habitacion: String,
    val accion: String
)

private fun formatearDuracion(totalSegundos: Long): String {
    val horas = totalSegundos / 3600
    val minutos = (totalSegundos % 3600) / 60
    val segundos = totalSegundos % 60
    return String.format(Locale.getDefault(), "%02d:%02d:%02d", horas, minutos, segundos)
}

private fun formatearHorasMinutos(totalSegundos: Long): String {
    val horas = totalSegundos / 3600
    val minutos = (totalSegundos % 3600) / 60
    return "${horas} h ${minutos} min"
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
    // Paleta del primer diseño bonito (negro profundo, tarjetas oscuras, morado y rosado neón)
    val bgBlack = Color(0xFF0A0A0F)
    val cardDark = Color(0xFF151520)
    val cardBorder = Color(0xFF252536)
    val accentPurple = Color(0xFF9D4EDD)
    val accentPink = Color(0xFFFF4D8D)
    val offGray = Color(0xFF5A5A6E)
    val greenOk = Color(0xFF22C55E)

    val gradientePrincipal = Brush.horizontalGradient(listOf(accentPink, accentPurple))

    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var pestanaActual by remember { mutableStateOf(0) } // 0: Inicio, 1: Historial, 2: Configuración
    var tarifaKwh by remember { mutableDoubleStateOf(180.0) }
    var ldrSimulado by remember { mutableIntStateOf(35) }

    var habitaciones by remember {
        mutableStateOf(
            listOf(
                Habitacion(1, "Living", 9.0, encendida = true, segundosAcumulados = 5143L),
                Habitacion(2, "Dormitorio", 9.0, encendida = true, segundosAcumulados = 2627L),
                Habitacion(3, "Cocina", 12.0, encendida = false, segundosAcumulados = 3100L),
                Habitacion(4, "Baño", 7.0, encendida = false, segundosAcumulados = 1450L),
                Habitacion(5, "Patio", 15.0, encendida = true, segundosAcumulados = 1025L)
            )
        )
    }

    val historial = remember {
        mutableStateListOf(
            EventoHistorial("08:15", "Dormitorio", "Encendida"),
            EventoHistorial("08:02", "Living", "Encendida"),
            EventoHistorial("07:45", "Patio", "Encendida")
        )
    }

    // Bottom sheet (Configuración)
    var mostrarSheet by remember { mutableStateOf(false) }
    var habitacionEditando by remember { mutableStateOf<Habitacion?>(null) }
    var campoNombre by remember { mutableStateOf("") }
    var campoPotencia by remember { mutableStateOf("9") }
    var campoTarifa by remember { mutableStateOf("180") }

    fun abrirFormulario(hab: Habitacion?) {
        habitacionEditando = hab
        campoNombre = hab?.nombre ?: ""
        campoPotencia = hab?.potenciaWatts?.let {
            if (it % 1.0 == 0.0) it.toInt().toString() else it.toString()
        } ?: "9"
        campoTarifa = if (tarifaKwh % 1.0 == 0.0) tarifaKwh.toInt().toString() else tarifaKwh.toString()
        mostrarSheet = true
    }

    fun agregarEvento(habitacion: String, accion: String) {
        val hora = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        historial.add(0, EventoHistorial(hora, habitacion, accion))
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            habitaciones = habitaciones.map { hab ->
                if (hab.encendida) hab.copy(segundosAcumulados = hab.segundosAcumulados + 1L) else hab
            }
        }
    }

    val encendidasCount = habitaciones.count { it.encendida }
    val totalSegundos = habitaciones.sumOf { it.segundosAcumulados }
    val costoEstimadoClp = habitaciones.sumOf { hab ->
        val kwhUsados = (hab.potenciaWatts / 1000.0) * (hab.segundosAcumulados / 3600.0)
        kwhUsados * tarifaKwh
    }.roundToInt()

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
                // 1 y 2. INICIO (con estilo del primer diseño + circulito LDR + 5 habitaciones + Modo Salida)
                0 -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        // Cabecera tipo primer diseño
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
                                modifier = Modifier.border(1.dp, accentPink.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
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

                        // Tarjeta de LUZ AMBIENTAL con el circulito de progreso (igual al primer diseño)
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

                                // Circulito indicador de progreso LDR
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
                                            sweepAngle = (ldrSimulado / 100f) * 360f,
                                            useCenter = false,
                                            style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                                        )
                                    }
                                    Text("🌙", fontSize = 14.sp)
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        // Píldora de estado (como la barrita verde/oscura del primer diseño)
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
                                    text = "$encendidasCount luces activas · Nivel ambiental bajo, iluminación recomendada",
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

                        // Lista de 5 habitaciones con el diseño de icono cuadrado iluminado + switch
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
                                                        "Encendida hace ${formatearDuracion(hab.segundosAcumulados)}"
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
                                                habitaciones = habitaciones.map {
                                                    if (it.id == hab.id) it.copy(encendida = encender) else it
                                                }
                                                agregarEvento(
                                                    hab.nombre,
                                                    if (encender) "Encendida" else "Apagada"
                                                )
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

                        // Botón Modo Salida con degradado rosado-morado
                        Button(
                            onClick = {
                                habitaciones = habitaciones.map { it.copy(encendida = false) }
                                agregarEvento("Todas las habitaciones", "Apagadas (Modo Salida)")
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("Todas las luces apagadas ✓")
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

                // 3. HISTORIAL
                1 -> {
                    val maxSegHab = (habitaciones.maxOfOrNull { it.segundosAcumulados } ?: 1L).coerceAtLeast(1L)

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
                                        val proporcion = (hab.segundosAcumulados.toFloat() / maxSegHab.toFloat()).coerceIn(0.04f, 1f)
                                        Column {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(hab.nombre, color = Color.White, fontSize = 13.sp)
                                                Text(
                                                    formatearHorasMinutos(hab.segundosAcumulados),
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
                                    text = "${ev.hora} · ${ev.habitacion} · ${ev.accion}",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }
                }

                // 4. CONFIGURACIÓN
                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = "Configuración",
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Tarifa actual: $${tarifaKwh.roundToInt()} CLP / kWh",
                            color = Color.Gray,
                            fontSize = 13.sp
                        )

                        Spacer(Modifier.height(12.dp))

                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(habitaciones, key = { it.id }) { hab ->
                                val potenciaTexto = if (hab.potenciaWatts % 1.0 == 0.0) {
                                    "${hab.potenciaWatts.toInt()} W"
                                } else {
                                    "${hab.potenciaWatts} W"
                                }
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
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${hab.nombre} · $potenciaTexto",
                                            color = Color.White,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Row {
                                            TextButton(onClick = { abrirFormulario(hab) }) {
                                                Text("Editar", color = accentPurple, fontWeight = FontWeight.Bold)
                                            }
                                            TextButton(onClick = {
                                                habitaciones = habitaciones.filterNot { it.id == hab.id }
                                                agregarEvento(hab.nombre, "Eliminada")
                                            }) {
                                                Text("Eliminar", color = accentPink, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. FORMULARIO (BOTTOM SHEET)
            if (mostrarSheet) {
                ModalBottomSheet(
                    onDismissRequest = { mostrarSheet = false },
                    containerColor = cardDark,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = if (habitacionEditando == null) "Nueva habitación" else "Editar habitación",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )

                        OutlinedTextField(
                            value = campoNombre,
                            onValueChange = { campoNombre = it },
                            label = { Text("Nombre", color = Color.Gray) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accentPink,
                                unfocusedBorderColor = offGray,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            )
                        )

                        OutlinedTextField(
                            value = campoPotencia,
                            onValueChange = { campoPotencia = it },
                            label = { Text("Potencia (W)", color = Color.Gray) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accentPink,
                                unfocusedBorderColor = offGray,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            )
                        )

                        OutlinedTextField(
                            value = campoTarifa,
                            onValueChange = { campoTarifa = it },
                            label = { Text("Tarifa ($/kWh)", color = Color.Gray) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accentPurple,
                                unfocusedBorderColor = offGray,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            )
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, bottom = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedButton(
                                onClick = { mostrarSheet = false },
                                modifier = Modifier.weight(1f).height(48.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Cancelar", color = Color.White)
                            }

                            Button(
                                onClick = {
                                    val nombreLimpio = campoNombre.trim().ifEmpty { "Habitación" }
                                    val potenciaVal = campoPotencia.replace(",", ".").toDoubleOrNull() ?: 9.0
                                    val tarifaVal = campoTarifa.replace(",", ".").toDoubleOrNull() ?: tarifaKwh
                                    tarifaKwh = tarifaVal

                                    val edit = habitacionEditando
                                    if (edit == null) {
                                        val nuevoId = (habitaciones.maxOfOrNull { it.id } ?: 0) + 1
                                        habitaciones = habitaciones + Habitacion(
                                            id = nuevoId,
                                            nombre = nombreLimpio,
                                            potenciaWatts = potenciaVal
                                        )
                                        agregarEvento(nombreLimpio, "Agregada (${potenciaVal.roundToInt()} W)")
                                    } else {
                                        habitaciones = habitaciones.map {
                                            if (it.id == edit.id) {
                                                it.copy(nombre = nombreLimpio, potenciaWatts = potenciaVal)
                                            } else {
                                                it
                                            }
                                        }
                                        agregarEvento(nombreLimpio, "Editada")
                                    }
                                    mostrarSheet = false
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = accentPink),
                                modifier = Modifier.weight(1f).height(48.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Guardar", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
fun EcoLightPreview() {
    EcoLightApp()
}

