# J4. Recibir un aviso de acreditación

Una acreditación confirmada genera un aviso que ayuda a la empresa a identificar y conciliar el cobro en ContaNube.

```mermaid
sequenceDiagram
    participant Core as Core bancario
    participant Banco as Banca Web Empresarial
    participant ContaNube as ERP
    actor Cliente as Cliente Pyme
    Core-)Banco: Publica el abono confirmado
    Banco->>Banco: Comprueba permiso y suscripción
    alt Permiso y suscripción vigentes
        Banco->>ERP: Envía el aviso firmado
        alt Entrega confirmada
            ERP->>ERP: Verifica la firma<br/>y guarda el aviso una sola vez
            ERP-->>Banco: Confirma la recepción
            ERP-->>Cliente: Muestra el cobro para conciliar
        else La entrega falla o falta confirmación
            opt Corresponde reintentar y el permiso sigue vigente
                Banco->>ERP: Reenvía con el mismo número de aviso
            end
        end
    else Falta el permiso o la suscripción
        Banco->>Banco: Omite el envío
    end
```

ContaNube confirma después de guardar el aviso o de reconocer uno que ya guardó. Si faltan avisos, puede consultar al Banco para recuperarlos. El Banco comprueba el permiso antes de entregarlos.

**Para revisar en el TO BE.** El Draw.io ubica «Notifica» antes de «Validar permisos del usuario». Aquí el Banco comprueba primero el permiso del aliado y la suscripción, incluso si el usuario no tiene una sesión abierta.

[Flujo AS IS y TO BE](../Diagramas%20de%20Flujo/Entregable%203%20-%20Flujos%20AS%20IS%20y%20TO%20BE%20final.drawio) · [C4](../Diagramas%20del%20C4/Entregable%203%20-%20C4.drawio) · [ADR de avisos](../../Anexos%20Cuarto%20Entregable/0006-avisos-de-acreditacion-por-evento.md) · [Contrato de acreditaciones](../../Anexos%20Quinto%20Entregable/Asincrono/asyncapi-acreditaciones.yaml) · [Contrato de gestión de avisos](../../Anexos%20Quinto%20Entregable/Sincrono/openapi-gestion-avisos.yaml)
