# ReciclajePPC

Aplicación Android en Kotlin y Jetpack Compose para coordinar recolecciones entre un generador y un reciclador. Firebase Authentication identifica al usuario y Cloud Firestore conserva las solicitudes, los participantes, el historial y los mensajes. Una misma cuenta puede alternar entre los dos roles desde su perfil.

## Abrir y ejecutar

1. Abre en Android Studio la carpeta que contiene `settings.gradle.kts`. La rama de entrega parte del commit `17374f2` de `main`.
2. En SDK Manager instala Android SDK Platform 37. El proyecto incluye Gradle Wrapper 9.5.0 y solicita un JDK 25 para el proceso de Gradle. Sincroniza el proyecto con conexión a internet.
3. En Firebase Console selecciona el proyecto `reciclajeapp-7c56b`. En **Authentication → Sign-in method** comprueba que **Correo electrónico/contraseña** esté habilitado. En **Firestore Database** comprueba que exista la base `(default)`. El archivo cliente `app/google-services.json` ya corresponde al paquete `com.udistrital.reciclajeppc`.
4. Ejecuta la prueba de Firebase que aparece más abajo antes de publicar reglas en el proyecto del equipo. Si hay reglas personalizadas activas para otras aplicaciones del mismo proyecto, intégralas con este archivo. La publicación sustituye las reglas activas de esa base.
5. Desde la carpeta raíz, con Firebase CLI instalada y una cuenta con acceso al proyecto, publica las reglas y el índice.

```bash
firebase login
firebase deploy --only firestore:rules,firestore:indexes --project reciclajeapp-7c56b
```

6. Selecciona el módulo **app** y un dispositivo Android 7.0 o posterior. Pulsa **Run ▶**. Para generar el APK de depuración y ejecutar las pruebas unitarias desde la terminal de Android Studio, usa los siguientes comandos.

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

El APK resultante se guarda en `app/build/outputs/apk/debug/app-debug.apk`.

## Probar el flujo con dos cuentas

| Paso | En el primer celular | En el segundo celular | Resultado esperado |
| --- | --- | --- | --- |
| 1 | Registra una cuenta y elige Generador. | Registra otra cuenta y elige Reciclador. | Ambas cuentas acceden a su propio perfil. Una contraseña incorrecta conserva la pantalla de acceso. |
| 2 | Publica papel con 4 kg exactos y plástico con un rango de 2 a 3 kg. Indica dirección, barrio y ubicación. | Abre Explorar y filtra por plástico. | Aparecen ambos materiales con su cantidad en el detalle. El peso estimado total es 6,5 kg. |
| 3 | Edita la solicitud pendiente y selecciona un día y una franja horaria. | Abre el detalle actualizado. Usa **Usar mi ubicación** para ordenar por cercanía y elegir radio. | El segundo celular ve el horario y la distancia en línea recta. |
| 4 | Consulta Mis solicitudes. | Acepta y abre la Agenda. | Ambos ven Aceptada. Una tercera cuenta ya no puede aceptarla. |
| 5 | Abre el chat y envía un mensaje. | Responde y pulsa **Estoy en camino**. | Ambos ven los mensajes y el nuevo estado. |
| 6 | Abre el Historial. | Pulsa **Marcar como completada** y abre el Historial. | La recolección figura como completada para los dos. |
| 7 | Publica otra solicitud. | Acéptala y cancela indicando un motivo. | El motivo queda visible en el detalle. El chat existente queda disponible para lectura. |

En el emulador Android, define una ubicación en **Extended controls → Location**. También puedes escribir las coordenadas en la solicitud. Los registros antiguos que carecen de GPS continúan visibles con el filtro de distancia desactivado. El idioma se cambia desde el login o el menú de roles. La recuperación envía el enlace al correo ingresado en el login. Si se interrumpe un registro antes de guardar el perfil, vuelve a **Crear cuenta** con el mismo correo y contraseña para terminarlo.

## Prueba de integración de Firebase

Con Node.js 20 o posterior, Java y Firebase CLI, ejecuta esta prueba desde la raíz.

```bash
firebase emulators:exec --project demo-reciclaje --only auth,firestore "node --test tests/pickup-emulators.mjs"
```

La prueba crea tres cuentas temporales en los emuladores locales de Authentication y Firestore. Comprueba el acceso al perfil privado, la edición, dos intentos simultáneos de aceptación, el acceso al chat, el paso por En camino y el registro del motivo de cancelación. El script apunta a los puertos locales 9099 y 8080. Las pruebas unitarias de Kotlin cubren las transiciones, los pesos y la distancia.

## Datos y compatibilidad

- Los códigos persistidos en `requests` son `AVAILABLE`, `ACCEPTED`, `ON_THE_WAY`, `COMPLETED` y `CANCELLED`. El generador puede editar mientras la solicitud está disponible. El reciclador asignado inicia el recorrido y confirma la entrega. Ambos participantes pueden cancelar una solicitud abierta.
- La asignación utiliza una transacción y las reglas validan por separado la identidad y el cambio de estado. El historial consulta las mismas solicitudes, por lo que conserva el responsable y el motivo.
- Las nuevas solicitudes guardan cantidades por material. El peso estimado usa el punto medio de cada rango. Las solicitudes antiguas conservan su peso total. Al editarlas se pide completar la información que no estaba registrada.
- Los datos de identificación y contacto permanecen en `users`. La búsqueda de personas consulta `publicProfiles`. Los perfiles de cuentas existentes se incorporan al listado público al iniciar sesión con esta versión. Conviene que los integrantes actualicen la app juntos al activar las nuevas reglas.
- Las conversaciones conservan los mensajes antiguos. Los mensajes nuevos se guardan en `conversations/{id}/messages`. Los usuarios pueden consultar un chat previo después de una cancelación. Las fotos nuevas se comparten como imágenes JPEG reducidas. Las antiguas referencias locales dependen del celular en que se eligieron.
- La app muestra cambios de estado mientras está abierta. El mapa con marcadores y las notificaciones push en segundo plano son funcionalidades opcionales del documento de alcance.
