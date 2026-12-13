# 0002. Consultas de saldos y movimientos mediante vistas de lectura

## Estado

Aceptado para el diseño del piloto.

## Contexto

ContaNube prevé consultar cada 30 segundos para unas 4.000 empresas. Con una cuenta y una solicitud por empresa, eso representa unas 133 solicitudes por segundo. El Core admite 50 TPS compartidas entre los canales nuevos y todavía se debe confirmar si esa cuota incluye las lecturas. Los movimientos del día están disponibles en el Core, mientras que el saldo disponible se recalcula en el cierre nocturno de las 23:00. [Enunciado, secciones 3 y 4](../Caso_Practico_Arquitecto_Integracion_APIs_Aspirante.pdf) · [Documento del caso, J2 y dominios D1 y D2](../Caso%20Practico%20Marcelo%20Olalla.docx)

### Alternativas consideradas

- **Consultar el Core con cada llamada del ERP.** Simplifica la lectura y devuelve el último dato que tenga el Core. La carga de ContaNube y de los futuros aliados se trasladaría directamente al sistema legado.
- **Enviar archivos periódicos al ERP.** Facilita planificar los horarios de carga. Introduce demoras y limita las consultas por cuenta que pide la alianza.
- **Consultar vistas actualizadas por el Banco.** Permite regular la carga al Core y responder a los ERP con una frecuencia distinta de la actualización de los datos.

## Decisión

El Sistema de Saldos y Movimientos atenderá al ERP desde vistas de lectura de las cuentas autorizadas. Los adaptadores consultarán `WS_ConsultaSaldo` y `WS_Movimientos` bajo una cuota acordada con Core. La respuesta incluirá los saldos contable y disponible, la fecha de cálculo del disponible y los movimientos paginados. El C4 separa la consulta de ContaNube de la actualización de las vistas. [C4](../Anexo%20Tercer%20Entregable/Entregable%203%20-%20C4.drawio)

## Consecuencias

- Una consulta del ERP puede responderse con el último dato disponible en la vista. El cliente conoce su vigencia y concilia desde ContaNube.
- El Banco debe acordar la frecuencia de actualización, el límite de antigüedad aceptable y cómo conocer la fecha del último cálculo del saldo disponible.
- El equipo debe validar una clave estable para los movimientos y comprobar que la paginación y las actualizaciones recuperen todos los registros sin duplicarlos.
- El J2 del TO BE debe mostrar la lectura desde las vistas y la actualización regulada desde Core. [Flujos AS IS y TO BE, J2](../Anexo%20Tercer%20Entregable/Entregable%203%20-%20Flujos%20AS%20IS%20y%20TO%20BE%20final.drawio)
