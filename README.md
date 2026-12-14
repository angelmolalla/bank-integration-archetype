# Banca Empresarial Conectada

Propuesta de integración para Banco Internacional. El piloto plantea conectar **ContaNube**, un ERP ficticio, con el Banco para que las pymes y empresas medianas consulten sus cuentas, inicien pagos a proveedores y reciban avisos de abonos sin intercambiar archivos. La empresa autoriza el acceso y el Banco conserva el control de las firmas y la ejecución de los pagos.

[Documento principal (PDF)](Caso%20Practico%20Marcelo%20Olalla.pdf) · [Documento editable](Caso%20Practico%20Marcelo%20Olalla.docx) · [Presentación](Banca%20Empresarial%20Conectada%20-%20Banco%20Internacional.pptx) · [Enunciado](Caso_Practico_Arquitecto_Integracion_APIs_Aspirante.pdf)

## Alcance de la solución

| Recorrido | Qué hace el Banco |
| --- | --- |
| **J1. Autorizar y revocar el acceso** | Autentica al cliente en el Banco y delega el acceso con OAuth 2.0. Verifica el consentimiento por empresa, cuenta y operación. Azure API Management es la entrada propuesta para los aliados. |
| **J2. Consultar saldos y movimientos** | Responde desde vistas de lectura y las actualiza por separado. Informa la fecha de cálculo del saldo disponible y entrega los movimientos por páginas para conciliación. |
| **J3. Pagar a proveedores y seguir el estado** | Registra la orden y devuelve un `paymentId`. Aplica la matriz de firmas del Banco. Para más de USD 10.000, creador y aprobador deben ser personas distintas. El diseño propone que DocuSign solicite la firma y que el Banco valide la evidencia. |
| **J4. Recibir un aviso de acreditación** | Usa una copia de los abonos confirmados y conserva el consumo de Prevención de Fraude. Envía un aviso HTTPS firmado al ERP y mantiene el mismo `eventId` al reintentar la entrega. |

**Estado del proyecto.** Los cuatro recorridos tienen diseño. El arquetipo implementa el registro y la consulta de pagos del J3, con autorización y aprobación de demostración y un simulador SOAP de `WS_Transferencia`.

## Entregables

| # | Entregable | Dónde está |
| --- | --- | --- |
| 1 | Entendimiento del negocio | [Documento principal](Caso%20Practico%20Marcelo%20Olalla.pdf) y [lista de actores](Anexos%20Primer%20Entregable/Anexo%20lista%20de%20actores.pdf). |
| 2 | Mapeo a BIAN 14.0.0 | Ocho dominios de servicio en el [documento principal](Caso%20Practico%20Marcelo%20Olalla.pdf) y [operaciones por dominio](Anexo%20Segundo%20Entregable/Anexo%20operaciones%20por%20dominio.pdf). |
| 3 | Arquitectura de solución | [C4 con C1 y C2](Anexos%20Tercer%20Entregable/Diagramas%20del%20C4/Entregable%203%20-%20C4.drawio), [flujos AS IS y TO BE](Anexos%20Tercer%20Entregable/Diagramas%20de%20Flujo/Entregable%203%20-%20Flujos%20AS%20IS%20y%20TO%20BE%20final.drawio), [secuencias J1 a J4](Anexos%20Tercer%20Entregable/Diagramas%20de%20Secuencia/) y [lista de tópicos](Anexos%20Tercer%20Entregable/Anexo%20Lista%20de%20topicos.docx). |
| 4 | Decisiones de arquitectura | [Índice de los ocho ADR](Anexos%20Cuarto%20Entregable/0000-record-architecture-decisions.md), del 0000 al 0007. |
| 5 | Contratos de API | OpenAPI 3.0.3 para [cuentas](Anexos%20Quinto%20Entregable/Sincrono/openapi-cuentas.yaml), [pagos](Anexos%20Quinto%20Entregable/Sincrono/openapi-pagos.yaml) y [gestión de avisos](Anexos%20Quinto%20Entregable/Sincrono/openapi-gestion-avisos.yaml). AsyncAPI 3.0.0 para [avisos de acreditación](Anexos%20Quinto%20Entregable/Asincrono/asyncapi-acreditaciones.yaml). |
| 6 | Arquetipo de pagos | [Código, ejecución y pruebas](Anexos%20Sexto%20Entregable/bi-msa-supplier-payment-cmd/README.md) con Java 21, Spring Boot y Gradle. |
| 7 | Guía para el tren | [Lineamientos para construir la siguiente API](Anexos%20Septimo%20Entregable/Lineamientos%20para%20construir%20la%20siguiente%20API.md). El documento principal estima 12 semanas para tres personas. |
| 8 | Bitácora de IA | [Usos, propuestas descartadas y beneficios](Anexos%20Octavo%20Entregable/Bit%C3%A1cora%20de%20IA.md). |

## Ejecutar el arquetipo

Usa JDK 21 con `JAVA_HOME` configurado, el puerto **8081** disponible y acceso a los repositorios de dependencias para el primer arranque. El proyecto usa Spring Boot 4.0.10 y Gradle Wrapper 9.2.0. Ejecuta los comandos desde la raíz en PowerShell.

```powershell
Set-Location 'Anexos Sexto Entregable/bi-msa-supplier-payment-cmd'
.\gradlew.bat check bootJar
.\gradlew.bat bootRun '--args=--payments.window.mode=OPEN'
```

En Linux o macOS, usa `./gradlew` en los dos comandos de Gradle. La aplicación usa H2 en local. [Swagger UI](http://127.0.0.1:8081/swagger-ui.html) muestra el contrato de pagos. Para ejecutar las solicitudes contra la API local, usa los [ejemplos cURL y Postman](Anexos%20Sexto%20Entregable/bi-msa-supplier-payment-cmd/README.md#desde-postman-con-curl).

| Operación | Resultado |
| --- | --- |
| `POST /v1/payments` | Registra la orden y devuelve `202` con el `paymentId`. La clave de idempotencia se controla por aliado y empresa. Repetir la clave con el mismo cuerpo recupera el pago original. Con otros datos, devuelve `409`. |
| `GET /v1/payments/{paymentId}` | Devuelve el estado registrado por el Banco para el aliado y la empresa autorizados. |

### Demo del pago en verificación

Detén la aplicación y vuelve a iniciarla en modo de timeout. Este ejemplo reduce la espera a dos segundos.

```powershell
.\gradlew.bat bootRun '--args=--payments.window.mode=OPEN --payments.simulator.mode=TIMEOUT_AFTER_DEBIT --payments.core-timeout=2s'
```

Crea un pago de demostración con una clave nueva. El simulador registra el débito y deja vencer el plazo de respuesta. Consulta el `paymentId` hasta ver `EN_VERIFICACION`. Repite la solicitud con el mismo cuerpo y la misma `Idempotency-Key`. La API devuelve el mismo identificador y el simulador conserva un solo débito. Operaciones puede cerrar el caso cuando cuenta con evidencia.

`check` ejecuta las pruebas y exige al menos **80 % de cobertura de líneas** con JaCoCo. El [README técnico](Anexos%20Sexto%20Entregable/bi-msa-supplier-payment-cmd/README.md) describe los escenarios de timeout durante la lectura de la respuesta, el código 99 del Core, las firmas, el cierre nocturno y los ambientes Kubernetes.

## Dónde hacer cambios

- **Interfaz con el aliado.** Actualiza el YAML del contrato, las rutas en `controller` y los datos de entrada y salida en `dto`.
- **Reglas y ejecución del pago.** Revisa `domain` y `service`. `dao` conserva la orden y la reserva de envío. `adapter/soap` contiene la conexión de demostración con el Core.
- **Configuración y pruebas.** Usa `application.properties` para los valores locales, `k8s/` para los ambientes y `src/test/` para comprobar cada cambio. Registra las decisiones que afecten al diseño en un ADR.

## Antes de habilitar el piloto

- **Acceso y firmas.** Habilitar la identidad para aliados, validar el uso de DocuSign y acordar la matriz de firmas y la evidencia que conserva el Banco.
- **Consultas y capacidad.** Confirmar los servicios de Consulta de Clientes y Consulta de Cuentas, qué operaciones cuentan dentro de las **50 transacciones por segundo** compartidas del Core y cuán antiguo puede ser un saldo para mostrarlo al ERP.
- **Cierre nocturno.** Acordar si una orden puede esperar entre **23:00 y 01:30**, hora del Banco. El diferimiento está deshabilitado por defecto en el arquetipo.
- **Pagos inciertos y avisos.** Definir cómo y en qué plazo Operaciones confirma un pago con evidencia. Acordar con Core y Prevención de Fraude la fuente de los eventos de acreditación antes de activar los avisos.
