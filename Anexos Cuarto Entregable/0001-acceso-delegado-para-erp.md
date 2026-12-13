# 0001. Acceso delegado para los ERP aliados

## Estado

Aceptado para el diseño del piloto.

## Contexto

ContaNube necesita consultar cuentas e iniciar pagos por cuenta de empresas que ya son clientes del Banco. Seguridad exige que la empresa conceda y pueda revocar el acceso, y que las credenciales de Banca Web se ingresen únicamente en el Banco. El Banco ya cuenta con un API Manager y un proveedor de identidad compatible con OAuth 2.0 y OpenID Connect. La conexión con aliados todavía debe habilitarse. [Enunciado, secciones 2 a 4](../Caso_Practico_Arquitecto_Integracion_APIs_Aspirante.pdf) · [Documento del caso, J1 y dominios D4 a D7](../Caso%20Practico%20Marcelo%20Olalla.docx)

### Alternativas consideradas

- **Usar una credencial técnica del aliado.** Facilita las llamadas entre sistemas. Habría que construir por separado el vínculo con la autorización de cada empresa, sus cuentas y la revocación.
- **Habilitar acceso delegado en las plataformas corporativas.** Reutiliza el inicio de sesión del Banco y permite registrar qué empresas, cuentas y operaciones habilita el cliente.

## Decisión

El usuario facultado iniciará sesión en el Banco y concederá acceso a ContaNube sobre cuentas y operaciones concretas. El proveedor de identidad emitirá un token de corta duración mediante el flujo de código de autorización con PKCE. El C2 propone **Azure API Management** como API Manager corporativo para el piloto. APIM valida el token y limita el tráfico por aliado. El Sistema de Autorización comprueba en cada operación el consentimiento vigente y el acceso a la cuenta solicitada. [C4](../Anexo%20Tercer%20Entregable/Entregable%203%20-%20C4.drawio) · [Buenas prácticas de OAuth 2.0](https://www.rfc-editor.org/rfc/rfc9700.html#section-2.1) · [Azure API Management](https://learn.microsoft.com/en-us/azure/api-management/api-management-key-concepts)

## Consecuencias

- El Banco puede habilitar otros ERP con las mismas APIs y políticas de entrada. Cada empresa conserva el control de sus propios permisos.
- La revocación bloquea nuevas solicitudes y entregas de avisos, aun cuando exista un token vigente. Los pagos ya enviados conservan su seguimiento hasta que se conozca el resultado.
- El Banco registra los accesos y las revocaciones con un identificador de correlación y limita los datos que se conservan en auditoría.
- Antes del piloto, Seguridad debe confirmar el proveedor de identidad, la habilitación de APIM para aliados y la política de renovación de acceso para la conciliación en segundo plano.
