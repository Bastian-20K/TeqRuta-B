# TeqRuta Android · API REST

## Desarrollo en el emulador

La variante debug usa `http://127.0.0.1:8181/` por defecto. Para conectar el emulador al backend local, configura el reenvío antes de abrir la aplicación:

```powershell
adb reverse tcp:8181 tcp:8181
adb reverse --list
```

Como alternativa, la propiedad configurable permite usar la dirección especial del emulador:

```powershell
.\gradlew.bat :app:assembleDebug "-PteqrutaApiUrl=http://10.0.2.2:8181/"
```

Android permite HTTP en debug únicamente hacia `127.0.0.1` y `10.0.2.2`. Release conserva una URL HTTPS obligatoria y la validación de certificados de OkHttp.

Con el backend ya en ejecución, desde PowerShell en la raíz de Android:

```powershell
.\gradlew.bat :app:kspDebugKotlin --stacktrace
Test-Path 'app/schemas/com.example.teqruta_b.data.local.AppDatabase/2.json'
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest --stacktrace
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:connectedDebugAndroidTest
```

La compilación con KSP exporta `2.json`. Conserva el esquema v1 y agrega el v2 exportado al versionar la migración.

1. Instala la app debug sin borrar sus datos si quieres verificar la migración. Inicia sesión con una cuenta de técnico creada en el backend.
2. Inicia y finaliza un viaje. Comprueba que cambie de pendiente a sincronizado y que en el backend aparezca un único registro con el mismo UUID.
3. Desconecta el emulador, finaliza un viaje y crea otro. Los datos deben quedar disponibles en el dispositivo. Al recuperar conectividad, verifica que el cierre se envíe antes del nuevo inicio.
4. Reabre la app, o deja vencer el token, y registra un viaje con la cuenta ya identificada. Pulsa **Reautenticar** al recuperar conexión. Comprueba que se envíe el pendiente.
5. Cierra sesión y entra con otra cuenta técnica. El historial y los pendientes de la primera cuenta no se muestran ni se envían con la segunda.

Para apuntar al mismo backend a través de un túnel HTTPS:

```powershell
.\gradlew.bat :app:assembleDebug "-PteqrutaApiUrl=https://TU-TUNEL/"
```

`teqrutaServidorId` identifica la instancia de datos. Conserva el mismo valor si solo cambia el túnel. Usa un valor distinto si conectas otra base o entorno, pues dos servidores pueden asignar el mismo identificador a personas distintas.

## Sesión, migración y cola

El login usa el contrato de `POST /api/auth/login` y extrae el sujeto de la respuesta del backend como identificador local. El JWT vive en memoria y la contraseña se mantiene solo en el formulario y en la solicitud en curso. Se conserva localmente la cuenta identificada para permitir trabajo offline tras expirar el token o reiniciar el proceso. Cerrar sesión oculta sus datos y conserva los registros en Room.

Room 2 mantiene los viajes v1 con propietario vacío. La app muestra un recuento de esos registros. Quedan fuera del historial de las cuentas y de la cola hasta que exista un procedimiento explícito para verificar su propietario.

WorkManager envía PUT por UUID, con trabajo serial por cuenta y restricción de red. Solo confirma una respuesta de la misma cuenta, UUID y revisión. Ante una caída de conexión, 429 o 5xx reintenta con backoff hasta cuatro veces por trabajo. Tras agotar el límite, los viajes quedan pendientes y se pueden volver a encolar con **Sincronizar**, una nueva escritura o una nueva autenticación. Un 401 pausa el envío para pedir login. Un 403 o 409 queda visible como error. Un 409 conserva los cambios locales y requiere reconciliación antes de reanudar el envío de ese viaje.

La interfaz lee Room. Esta fase sube los cambios locales y guarda la confirmación del servidor. Importar historial remoto a otro dispositivo y resolver conflictos desde la interfaz quedan pendientes.
