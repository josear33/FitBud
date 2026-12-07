# [CHG-0004] Control BLE de Resistencia, Logger BLE en Fichero y Entorno 3D Enriquecido

- **ID:** `CHG-0004`
- **Estado:** `Superseded`
- **Sustituido por:** [`PROTO-0002`](../protocols/ble-ftms/PROTO-0002-proform-sport-rl.md), [`UI-0005`](../ui/UI-0005-filament-sceneview-3d-engine.md), [`CHG-0015`](./CHG-0015-hevy-plans-persistence-calendar-drive-icon-and-ux-polish.md)
- **Fecha:** `2026-12-05`
- **Specs afectadas:** `PROTO-0001`, `PROTO-0002`, `SPEC-0001`, `SPEC-0002`

---

## 1. Control automático de resistencia y diagnóstico BLE (`#1`)

1. **Ajustes en `FitnessMachineBleClient`:**
   - Detección automática del tipo de escritura soportado por la característica (`WRITE_TYPE_DEFAULT` vs `WRITE_TYPE_NO_RESPONSE`) en `00001534-...` y `0x2AD9`.
   - En **ProForm Sport RL (`PROTO-0002`)**: espaciado completo de `200 ms` entre `unlockResistancePacket()`, `buildResistancePacket(level)` y `noOpData4`, registrando el resultado GATT (`onDone` / `onFail`) de cada escritura.
   - En **FTMS (`PROTO-0001`)**: secuencia estricta `Request Control (0x00)` → esperar confirmación `0x80` → `Start or Resume (0x07)` → esperar confirmación `0x80` → `Set Target Resistance Level (0x04)` con fallback automático (`uint8 x10` → `sint16 x10` → `uint8 x1`).
2. **Logger exclusivo de comunicación Bluetooth (`BleCommunicationLogger`):**
   - Registra exclusivamente eventos de comunicación BLE en tiempo real en `filesDir/ble_logs/fitbud_ble_comm.log` (conexión, servicios/características descubiertas y sus propiedades, tramas TX `btinit`/polling/resistencia en hex, confirmaciones GATT y tramas RX decodificadas o ignoradas; nunca métricas personales ni otros módulos).
   - Rotación automática al superar `512 KB` manteniendo las últimas entradas.
3. **Envío por correo desde `Dispositivos`:**
   - Botón `Enviar logs BLE por correo` en `DeviceDiscoveryScreen` que abre el cliente de correo (`Intent.ACTION_SEND` con `FileProvider` adjuntando `fitbud_ble_comm.log`).

---

## 2. Entorno 3D procedural enriquecido (`#2`)

1. **Animación del agua en GPU:**
   - Desplazamiento ondulatorio en tiempo real en *vertex shader* (`uTime`) y brillo solar dinámico sobre las facetas del agua.
2. **Posición dinámica del sol:**
   - Trayectoria solar variable (azimut y elevación) que actualiza la posición del disco solar y el reflejo especular sobre el agua.
3. **Riberas irregulares:**
   - Contorno orgánico de orillas mediante suma de armónicos periódicos en `Z` (ensanchamientos, entrantes, franja de arena/roca y bloques rocosos).
4. **Mayor detalle y elementos aleatorios:**
   - Nubes *low-poly*, rocas de orilla, boyas/farolas de paseo, cumbres nevadas en lago alpino y entidades aéreas aleatorias animadas (**bandadas de pájaros** con aleteo y **aviones** cruzando el cielo).
