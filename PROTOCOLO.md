
# PROTOCOLO DE COMUNICACIÓN - ECO LIGHT

## 1. Descripción

La aplicación Eco Light utilizará comunicación Wi-Fi
y HTTP REST para conectarse con el ESP32.

Durante el desarrollo se utilizará MockDispositivoService
para simular la comunicación.

## 2. Encender una luz

Método: POST

Ruta: /luces/{id}

Body:
{"ESTADO":"on"}

Respuesta:
{"ok":true,"id":3,"estado":"ON"}

## 3. Apagar una luz

Método: POST

Ruta: /luces/{id}

Body:
{"ESTADO":"off"}

Respuesta:
{"ok":true,"id":3,"estado":"OFF"}

## 4. Apagar todas las luces

Método: POST

Ruta: /luces/apagar-todo

Respuesta:
{"ok":true,"apagadas":5}

## 5. Consultar estado

Método: GET

Ruta: /estado

Respuesta:
{"luces":[...],"ldr":42}

## 6. Errores

DISPOSITIVO_NO_RESPONDE:
El dispositivo no responde.

ID_INVALIDO:
El identificador de habitación no existe.

## 7. Sensor LDR

Entrega valores de luminosidad ambiental
entre 0 y 100 %.

No mide el consumo eléctrico.

## 8. Simulación

- Retardo de 300 milisegundos.
- Errores aproximados del 10 %.
- Encendido y apagado de luces.
- Apagado general.
- Lecturas simuladas del sensor LDR.

## 9. Integración futura

HttpDispositivoService permitirá reemplazar
la simulación por solicitudes HTTP REST
reales hacia el ESP32.
