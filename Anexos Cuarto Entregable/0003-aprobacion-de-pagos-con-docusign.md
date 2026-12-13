# 0003. Aprobación de pagos a proveedores con DocuSign

## Estado

Aceptado para el diseño del piloto. El uso con clientes queda sujeto a la validación de Seguridad, Cumplimiento y Negocio.

## Contexto

La empresa inicia el pago desde ContaNube y el Banco conserva sus reglas de firma. Para pagos superiores a USD 10.000, el creador y el aprobador deben ser personas distintas. Cada aprobación debe poder asociarse a una orden concreta. [Enunciado, sección 3](../Caso_Practico_Arquitecto_Integracion_APIs_Aspirante.pdf) · [Documento del caso, J3](../Caso%20Practico%20Marcelo%20Olalla.docx)

### Alternativas consideradas

- **Completar la aprobación en Banca Web Empresas.** Reutiliza el canal y el proceso de firma actual. Requiere habilitar allí las órdenes iniciadas desde el ERP.
- **Completar la aprobación en el ERP.** Mantiene la experiencia en ContaNube. Aumenta el trabajo para demostrar y auditar las facultades de los firmantes con cada aliado.
- **Usar DocuSign con una invitación por correo.** Facilita que el aprobador reciba el enlace y que el Banco recupere la evidencia de firma. Agrega una dependencia externa que debe validar el Banco.

## Decisión

Pagos a Proveedores aplicará la matriz de firmas del Banco a todas las órdenes. Cuando la matriz exija una aprobación, el servicio solicitará la firma a DocuSign y el aprobador recibirá un enlace por correo. El Banco verificará el origen de la confirmación, la identidad y las facultades del firmante, y asociará la evidencia al `paymentId` y a la versión de la orden. Mientras falte una firma requerida, el pago seguirá **Pendiente de firma**. [C4](../Anexo%20Tercer%20Entregable/Entregable%203%20-%20C4.drawio) · [Flujos AS IS y TO BE, J3](../Anexo%20Tercer%20Entregable/Entregable%203%20-%20Flujos%20AS%20IS%20y%20TO%20BE%20final.drawio) · [Confirmaciones y seguridad de DocuSign](https://developers.docusign.com/platform/webhooks/connect/validation-and-security)

## Consecuencias

- ContaNube consulta el estado del pago mientras el Banco verifica y conserva la evidencia. Un cambio material de la orden requiere aplicar la matriz nuevamente a la nueva versión.
- Los pagos de hasta USD 10.000 siguen las reglas de firma vigentes. Cumplimiento debe confirmar cómo aplica la regla al monto exacto de USD 10.000.
- El piloto requiere acordar la verificación del firmante, los datos que se comparten con DocuSign y la conservación de la evidencia. El TO BE debe mostrar la evaluación de la matriz antes del envío de cualquier orden.
