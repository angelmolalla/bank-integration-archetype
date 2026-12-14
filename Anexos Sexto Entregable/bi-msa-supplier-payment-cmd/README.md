# Arquetipo de pagos a proveedores

`bi-msa-supplier-payment-cmd` registra y sigue una orden de pago iniciada por ContaNube. El ejemplo ejecuta el flujo J3 contra un simulador SOAP de `WS_Transferencia`. El contrato de referencia del aliado está en [contracts/openapi-pagos.yaml](contracts/openapi-pagos.yaml).

## Qué necesitas

- JDK 21 y `JAVA_HOME` apuntando a ese JDK.
- Acceso a los repositorios públicos para la primera descarga de Gradle y sus dependencias. El proyecto incluye Gradle Wrapper 9.2.0 y usa Spring Boot 4.0.10.
- El puerto local 8081 disponible. Puedes cambiarlo con `SERVER_PORT`.

## Cómo ejecutar

Abre PowerShell en la carpeta de este README.

```powershell
.\gradlew.bat --version
.\gradlew.bat check
.\gradlew.bat bootRun '--args=--payments.window.mode=OPEN'
```

En Linux o macOS, usa `./gradlew` o `sh ./gradlew` con los mismos argumentos. La API escucha en `http://127.0.0.1:8081`. Si prefieres ejecutar el JAR, usa `.\gradlew.bat bootJar` y luego `java -jar .\build\libs\bi-msa-supplier-payment-cmd-0.1.0.jar --payments.window.mode=OPEN`.

## Variables de entorno

[application.properties](src/main/resources/application.properties) define las variables que lee Spring Boot y sus valores locales. En PowerShell puedes fijarlas antes de iniciar la aplicación.

```powershell
$env:SERVER_PORT = '8081'
$env:PAYMENTS_WINDOW_MODE = 'OPEN'
$env:PAYMENTS_CORE_TIMEOUT = '8s'
.\gradlew.bat bootRun
```

| Variable | Valor local | Para qué se usa |
| --- | --- | --- |
| `SERVER_PORT` | `8081` | Puerto HTTP para pagos y Swagger. |
| `SERVER_ADDRESS` | `127.0.0.1` | Dirección de escucha. Kubernetes usa `0.0.0.0` para que el Service alcance al contenedor. |
| `PAYMENTS_APP_NAME` | `bi-msa-supplier-payment-cmd` | Nombre de la aplicación. |
| `PAYMENTS_DB_URL` | H2 en `data/BI_SUPPLIER_PAYMENT_CMD_DB` | URL JDBC. Cada ambiente Kubernetes configura su instancia de SQL Server. |
| `PAYMENTS_DB_USER` y `PAYMENTS_DB_PASSWORD` | `sa` y contraseña vacía en H2 local | Credenciales de la base. Kubernetes las obtiene del Secret `payments-db`. |
| `PAYMENTS_DB_INIT_MODE` | `always` | Inicializa H2 con el esquema local. En Kubernetes se usa `never` y el esquema se aplica por separado. |
| `PAYMENTS_CORE_TIMEOUT` | `8s` | Tiempo máximo para recibir la respuesta completa de `WS_Transferencia`, incluido el cuerpo. |
| `PAYMENTS_SIMULATOR_MODE` | `OK` | Modo del simulador. También acepta `TIMEOUT_AFTER_DEBIT`, `TIMEOUT_DURING_BODY` y `ERROR_99`. |
| `PAYMENTS_WINDOW_MODE` | `LIVE` | Aplica el horario real del caso. Para pruebas, usa `OPEN` o `CLOSED`. |
| `PAYMENTS_DEFER_ENABLED` | `false` | Permite guardar pagos aprobados durante el cierre para enviarlos al reabrir. |
| `PAYMENTS_WORKER_DELAY_MS` | `500` | Intervalo entre ciclos del trabajador de pagos, en milisegundos. |
| `PAYMENTS_DEMO_ENABLED` | `true` | Habilita el simulador, los tokens ficticios y las rutas internas de demo. |
| `PAYMENTS_SWAGGER_ENABLED` | `true` | Habilita Swagger UI. |

## Swagger UI

Con la aplicación levantada, abre [Swagger UI en el puerto 8081](http://127.0.0.1:8081/swagger-ui.html). Allí puedes consultar las dos rutas de pagos, sus esquemas y sus respuestas. Swagger carga [el YAML original de pagos del entregable 5](http://127.0.0.1:8081/contracts/openapi-pagos.yaml).

El YAML conserva la URL ilustrativa del API Manager del entregable 5. Usa Postman o los comandos siguientes para enviar solicitudes a la API local. Si cambias `SERVER_PORT`, usa ese puerto en Swagger y Postman.

### Registrar y consultar un pago

#### Desde PowerShell

En otra consola PowerShell, ejecuta estos comandos con datos ficticios.

```powershell
$api = 'http://127.0.0.1:8081'
$headers = @{
  Authorization = 'Bearer demo-erp'
  'Idempotency-Key' = [guid]::NewGuid().ToString()
  'X-Correlation-Id' = 'demo-pagos-01'
}
$body = @{
  sourceAccountId = 'cta_demo_01'
  destination = @{ type = 'INTERNA'; accountNumber = '0000004501' }
  amount = @{ amountMinor = 150000; currency = 'USD' }
  reference = 'FACT-DEMO-01'
} | ConvertTo-Json -Depth 4

$payment = Invoke-RestMethod "$api/v1/payments" -Method Post -Headers $headers `
  -ContentType 'application/json' -Body $body
$payment
Invoke-RestMethod "$api/v1/payments/$($payment.paymentId)" -Headers $headers
```

#### Desde Postman con cURL

En Postman, abre **Import** y pega cada comando cURL por separado. Abre la solicitud importada y presiona **Send**. [Guía de Postman para importar cURL](https://learning.postman.com/v11/docs/getting-started/importing-and-exporting/importing-curl-commands)

**Registrar el pago**

```bash
curl --request POST 'http://127.0.0.1:8081/v1/payments' \
  --header 'Authorization: Bearer demo-erp' \
  --header 'Content-Type: application/json' \
  --header 'Idempotency-Key: demo-postman-001' \
  --header 'X-Correlation-Id: demo-pagos-01' \
  --data-raw '{"sourceAccountId":"cta_demo_01","destination":{"type":"INTERNA","accountNumber":"0000004501"},"amount":{"amountMinor":150000,"currency":"USD"},"reference":"FACT-DEMO-01"}'
```

**Consultar el estado**

Copia el `paymentId` de la respuesta del POST y reemplaza `REEMPLAZA_CON_PAYMENT_ID` en la URL de la solicitud importada.

```bash
curl --request GET 'http://127.0.0.1:8081/v1/payments/REEMPLAZA_CON_PAYMENT_ID' \
  --header 'Authorization: Bearer demo-erp' \
  --header 'X-Correlation-Id: demo-pagos-01'
```

El primer POST registra la orden con `202` y devuelve el `paymentId` y el encabezado `Location`. Con el simulador en modo `OK`, consulta el mismo ID hasta ver `EJECUTADO`. Para probar la idempotencia, vuelve a enviar el POST con la misma `Idempotency-Key` y el mismo cuerpo. Debe devolver `200` con el mismo `paymentId`. Si cambias el cuerpo y mantienes la clave, obtienes `409`. Usa una clave nueva por cada orden nueva, también si ya usaste la clave de ejemplo.

### Reproducir el timeout después del débito

Detén la aplicación con `Ctrl+C` y arráncala con el modo de timeout. El valor normal del adaptador es 8 segundos. Esta demo usa 2 segundos para acortar la prueba.

```powershell
.\gradlew.bat bootRun '--args=--payments.window.mode=OPEN --payments.simulator.mode=TIMEOUT_AFTER_DEBIT --payments.core-timeout=2s'
```

1. Crea una orden nueva con otra `Idempotency-Key`. En PowerShell, cambia `$headers['Idempotency-Key']` por un UUID nuevo. En Postman, cambia ese encabezado en el POST, por ejemplo a `demo-postman-002` si aún está libre. Conserva el nuevo `paymentId`.
2. Consulta el pago. Después del timeout pasa a `EN_VERIFICACION`. Repite el POST con esa misma clave y el mismo cuerpo. Debe devolver el mismo ID y mantener el estado.
3. Revisa la prueba automatizada `PaymentTimeoutTest`. Comprueba que el simulador registró **un solo débito**, incluso después del reintento, y que el mismo pago pasa a `EJECUTADO` cuando Operaciones aporta el comprobante verificado.

Para probar una respuesta que se detiene a medias, arranca con `--payments.simulator.mode=TIMEOUT_DURING_BODY` y repite los pasos con una clave nueva. El simulador registra el débito y empieza a responder. Al vencer el plazo para leer el cuerpo, la API deja el pago en `EN_VERIFICACION`. Repetir el POST devuelve el mismo `paymentId` y el Core conserva un solo débito. Este caso está cubierto en `PaymentBodyTimeoutTest`.

Para mostrar la investigación en la demo, `GET /demo/core/debits?account=cta_demo_01&date=AAAA-MM-DD` lista los comprobantes ficticios de la cuenta y fecha del Banco. Con `Authorization: Bearer demo-operador`, envía a `POST /demo/payments/{paymentId}/resolution` el JSON `{"outcome":"EJECUTADO","receipt":"<UUID del comprobante verificado>","evidenceId":"CASO-DEMO-01"}`. Usa el comprobante de ese débito. Si hay varios candidatos, el operador debe confirmar cuál corresponde al pago. La coincidencia por cuenta, monto y fecha por sí sola es insuficiente en el Core real. El modo `ERROR_99` también mantiene el pago en `EN_VERIFICACION`.

### Firmas y ventana del Core

- La matriz de **demo** permite el despacho directo hasta USD 10.000. Sobre ese monto deja el pago en `PENDIENTE_FIRMA`. Para simular la confirmación de firma, llama a `POST /demo/payments/{paymentId}/approval` con `Authorization: Bearer demo-aprobador`. `demo-creador-firmante` representa a la misma persona que creó la orden y recibe `403`. La matriz definitiva es la del Banco.
- Por defecto, `LIVE` aplica el cierre de **23:00 a 01:30** en la zona `America/Guayaquil`. Primero prueba con `OPEN` para tener un resultado reproducible a cualquier hora. Usa `--payments.window.mode=CLOSED` para demostrar el cierre.
- El diferimiento queda deshabilitado por defecto, según la decisión pendiente del ADR 0004. Una orden nueva lista para ejecución recibe `503` y `Retry-After` durante el cierre. Con `--payments.window.defer-enabled=true`, queda en `EN_ESPERA_DE_VENTANA` con `earliestExecutionAt`. El trabajador usa el estado y la hora guardados en la base para tomar el primer envío al reabrir.

## Cómo está organizado

| Ubicación | Responsabilidad |
| --- | --- |
| `contracts/` y `controller/` | OpenAPI del entregable 5 y rutas REST. |
| `dto/` | Cuerpos de entrada y salida, con las validaciones del contrato. |
| `domain/` | Orden, estados, umbral de firma, ventana y contrato de salida hacia el Core. |
| `service/` y `service/impl/` | Interfaces y servicios que coordinan el registro, la aprobación, el envío al Core y su seguimiento. |
| `dao/` y `dao/impl/` | Acceso a datos por interfaz. JDBC persiste la orden y evita envíos concurrentes con cambios de estado condicionados. |
| `exception/` y `config/` | Manejo centralizado de errores y trazabilidad de las solicitudes. |
| `adapter/soap/` | Adaptador `WS_Transferencia` y simulador SOAP local en un puerto separado. |

La API reúne en un ejecutable las funciones de `bi-msa-supplier-payment-cmd`, `bi-msa-supplier-payment-query` y `bi-msa-supplier-payment-orchestrator`. `WsTransferenciaAdapter` cumple el papel de `bi-msa-payment-resilience`. En local, consulta y escritura comparten H2. Los manifiestos preparan la conexión con SQL Server. Los tokens de demo y las rutas `/demo` usan datos ficticios en local, dev y test.

La clave es única por aliado y empresa. Antes de llamar al Core, la aplicación guarda la reserva del intento. Si la aplicación cae antes de conocer el resultado, una reserva vencida pasa a `EN_VERIFICACION`. Una orden incierta se resuelve con evidencia, sin reenviarla al Core. El simulador guarda cada débito sin recibir `paymentId`, la clave de idempotencia ni la referencia del ERP.

## Errores de la API

`GlobalExceptionHandler` usa `ProblemDetail` de Spring para responder con `application/problem+json`. El cuerpo incluye `type`, `title`, `status`, `detail`, `code` y `correlationId`. Este último coincide con `X-Correlation-Id` en la respuesta.

Para investigar un pago con soporte, indica su `paymentId` y el `X-Bank-Trace-Id` que devolvió el POST. El Banco genera esa traza y la usa en los registros de la solicitud y del procesamiento. El valor de correlación que envía el ERP se usa en la respuesta HTTP. Si se despacha un pago registrado con una versión anterior, los registros usan su `paymentId` para la trazabilidad.

| HTTP | Cuándo aplica |
| --- | --- |
| `400` | Solicitud inválida. |
| `401` | Token ausente o inválido. |
| `403` | El actor autenticado carece del permiso requerido. |
| `404` | El pago no existe o no pertenece al aliado y empresa consultados. |
| `409` | La clave de idempotencia ya corresponde a una solicitud con otros datos. |
| `422` | La solicitud es legible, pero la operación no se admite. |
| `500` | Falla interna inesperada. Se devuelve un mensaje genérico para soporte. |
| `503` | Cierre con diferimiento deshabilitado o dependencia temporalmente indisponible. |

El timeout ambiguo de una orden ya enviada se refleja en su estado `EN_VERIFICACION`. El aliado lo consulta con el mismo `paymentId`.
El límite de tráfico y su respuesta `429` corresponden al API Manager del C4.

## Pruebas y cobertura

```powershell
.\gradlew.bat check bootJar
```

El comando ejecuta las pruebas y exige al menos **80 % de cobertura de líneas** del código de aplicación con JaCoCo. Si baja del mínimo, `check` falla. Consulta el [reporte HTML](build/reports/jacoco/test/html/index.html) y el [reporte XML](build/reports/jacoco/test/jacocoTestReport.xml) después de ejecutar Gradle.

La última verificación ejecutó **16 pruebas** y alcanzó **86,67 % de cobertura de líneas**. Incluye el pago confirmado, los timeouts antes de recibir la respuesta y durante su lectura, la protección de la correlación en los registros, los reintentos concurrentes, el cierre nocturno, los errores HTTP y la carga del contrato original en Swagger.

## Kubernetes

[k8s/](k8s/) contiene una base común y tres configuraciones Kustomize. Cada una usa su propio namespace y configura el puerto, la URL JDBC y el modo de operación mediante `payments.env`.

| Ambiente | Namespace | Modo |
| --- | --- | --- |
| `dev` | `pagos-dev` | Simulador en `OK` y Swagger habilitado. |
| `test` | `pagos-test` | Simulador en `TIMEOUT_AFTER_DEBIT` para reproducir el caso crítico. |
| `production` | `pagos-production` | Ventana del Banco, Swagger y simuladores deshabilitados. La plantilla queda en cero réplicas hasta incorporar los adaptadores reales de autorización y Core. |

1. Ajusta la imagen del registro en el `kustomization.yaml` del ambiente y el host de SQL Server en `payments.env`. La imagen se construye desde el JAR con `docker build -t bi-msa-supplier-payment-cmd:0.1.0 .`.
2. Aprovisiona la base del ambiente. Ejecuta [el esquema SQL Server](k8s/sqlserver/schema.sql) con el usuario de despliegue y, para dev y test, también [el esquema del simulador](k8s/sqlserver/demo-schema.sql).
3. Provisiona el Secret `payments-db` en cada namespace con las claves `PAYMENTS_DB_USER` y `PAYMENTS_DB_PASSWORD`.
4. Renderiza cada ambiente con `kubectl kustomize k8s/dev`, `kubectl kustomize k8s/test` o `kubectl kustomize k8s/production`. Si el equipo despliega la demo de dev, puede acceder con `kubectl -n pagos-dev port-forward svc/bi-msa-supplier-payment-cmd 8081:8081`.

Se verificó el renderizado de los tres ambientes y se probó el esquema con SQL Server 2022 en un contenedor local. El pago quedó `EN_VERIFICACION` tras el timeout y el reintento devolvió el mismo `paymentId` con un solo débito registrado.

## Cómo usarlo en un tren

1. Copia el proyecto y cambia el nombre en `settings.gradle`, `spring.application.name` y el paquete Java, según el C4 de la nueva API.
2. Define el OpenAPI de la nueva capacidad y alinea las rutas y validaciones en `controller/` y `dto/`. Actualiza el YAML que publica Swagger y conserva el formato de errores y la correlación.
3. Implementa las reglas en `domain/` y su coordinación en `service/impl/`. Declara los contratos de servicios y persistencia en `service/` y `dao/`.
4. Sustituye los permisos y simuladores locales por las integraciones que correspondan. Define qué operaciones pueden reintentarse y cómo verificar un resultado incierto antes de reintentar una escritura.
5. Actualiza las pruebas con un caso exitoso, errores del contrato y fallas de cada dependencia. Ejecuta `.\gradlew.bat check bootJar` y documenta cómo reproducir esos escenarios.

Referencias del ejercicio. J3 del TO BE, C2 del C4, sección 7 del enunciado y ADR 0003, 0004, 0005 y 0007.
