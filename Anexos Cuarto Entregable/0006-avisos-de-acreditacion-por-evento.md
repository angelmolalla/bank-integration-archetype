# 0006. Avisos de acreditación a partir de eventos del Core

## Estado

Aceptado para el diseño del piloto. La distribución de eventos se valida con Core y Prevención de Fraude.

## Contexto

ContaNube necesita enterarse de los cobros recibidos sin consultar constantemente los movimientos. El Core puede publicar las acreditaciones confirmadas en una cola que hoy usa Prevención de Fraude. La empresa debe poder autorizar o revocar los avisos por cuenta. [Enunciado, secciones 2 a 4](../Caso_Practico_Arquitecto_Integracion_APIs_Aspirante.pdf) · [Documento del caso, J4](../Caso%20Practico%20Marcelo%20Olalla.docx)

### Alternativas consideradas

- **Consultar movimientos para detectar abonos.** Reutiliza la consulta que ya necesita el ERP. Repite llamadas y el aviso llega cuando se hace la siguiente consulta.
- **Enviar un aviso por cada acreditación confirmada.** Se apoya en el evento que emite el Core. Requiere manejar las entregas fallidas y confirmar la autorización del destinatario.

## Decisión

La integración recibirá una copia independiente de las acreditaciones publicadas por el Core. Prevención de Fraude tendrá su propio consumo. El Sistema de Cobros recibirá el evento en `accounts.credit.confirmed`, verificará la suscripción y solicitará su envío en `notifications`. El Sistema de Notificaciones entregará el aviso a ContaNube por webhook HTTPS y mantendrá el mismo `eventId` en cada reintento. Antes de entregar o recuperar un aviso, el Banco comprobará el consentimiento vigente. [Flujos AS IS y TO BE, J4](../Anexo%20Tercer%20Entregable/Entregable%203%20-%20Flujos%20AS%20IS%20y%20TO%20BE%20final.drawio) · [Anexo de tópicos](../Anexo%20Tercer%20Entregable/Anexo%20Lista%20de%20topicos.docx)

## Consecuencias

- ContaNube puede conocer un cobro al recibir el aviso y usar el `eventId` para evitar registrarlo dos veces.
- Una entrega fallida puede reintentarse o recuperarse. El Banco debe acordar con ContaNube cómo autenticar el webhook, confirmar la recepción y recuperar avisos pendientes.
- Core y Prevención de Fraude deben validar cómo distribuir la copia y cómo identificar de forma estable cada acreditación antes del piloto.
