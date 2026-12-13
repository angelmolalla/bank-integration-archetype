# 0005. Seguimiento de pagos con resultado incierto

## Estado

Aceptado para el diseño del piloto.

## Contexto

`WS_Transferencia` puede terminar en timeout a los 8 segundos aunque el débito se haya realizado. El Core tampoco controla duplicados ni conserva la referencia de origen. El servicio de consulta busca por cuenta y fecha, por lo que dos transferencias parecidas pueden dejar dudas sobre el resultado. [Enunciado, secciones 3, 4 y 7](../Caso_Practico_Arquitecto_Integracion_APIs_Aspirante.pdf) · [Documento del caso, J3 y dominio D8](../Caso%20Practico%20Marcelo%20Olalla.docx)

### Alternativas consideradas

- **Reenviar automáticamente después del timeout.** Puede resolver una interrupción temporal. También puede repetir un débito que ya se realizó.
- **Mantener un estado consultable y verificar el resultado antes de resolverlo.** Protege al cliente de un segundo débito. Requiere seguimiento del Banco y puede demorar la confirmación final.
- **Agregar al Core una referencia única consultable.** Facilitaría una conciliación automática más fiable. Depende de un cambio en el legado que el piloto todavía no tiene.

## Decisión

El Banco registrará la orden con una clave de idempotencia por aliado y empresa. Si ContaNube repite la misma solicitud con la misma clave, recuperará el `paymentId` original. El Sistema de Pagos reservará y registrará el intento antes de invocar al Core, de modo que dos tareas simultáneas para la misma orden no puedan enviarla dos veces. Si un timeout o el error genérico 99 dejan incierto el resultado, el pago queda **En verificación**, sin reenvío automático. El operador usará `WS_ConsultaTransferencia` y la evidencia disponible para cerrar el caso. ContaNube podrá consultar el estado por el mismo `paymentId`. [Flujos AS IS y TO BE, J3](../Anexo%20Tercer%20Entregable/Entregable%203%20-%20Flujos%20AS%20IS%20y%20TO%20BE%20final.drawio) · [C4](../Anexo%20Tercer%20Entregable/Entregable%203%20-%20C4.drawio)

## Consecuencias

- Una repetición de la solicitud por parte del ERP trae el pago existente. Si esa clave llega con datos distintos, la API rechaza la solicitud.
- El Banco conserva el pago consultable y publica un resultado final cuando tenga evidencia concluyente. Operaciones debe definir quién lo investiga, el plazo y cuándo escalarlo.
- El arquetipo debe probar el caso en que el simulador realiza el débito, se pierde la respuesta y el ERP vuelve a enviar la solicitud.
