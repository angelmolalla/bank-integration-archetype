# J2. Consultar saldos y movimientos

La empresa consulta desde ContaNube y usa la información para conciliar sus cuentas.

```mermaid
sequenceDiagram
    actor Cliente as Cliente Pyme
    participant ContaNube as ERP
    participant Banco as Banca Web Empresarial
    participant Core as Core bancario

    par Consulta desde ContaNube
        Cliente->>ERP: Consulta saldos y movimientos
        ERP->>Banco: Indica la cuenta y el período
        Banco->>Banco: Valida el permiso<br/>y revisa la vigencia de los datos
        alt Hay permiso y datos vigentes
            Banco-->>ERP: Entrega saldos y movimientos paginados
            ERP-->>Cliente: Muestra la información para conciliar
        else Falta permiso o información vigente
            Banco-->>ERP: Informa el motivo
            ERP-->>Cliente: Muestra el mensaje
        end
    and El Banco actualiza los datos por separado
        Banco->>Core: Solicita los saldos y movimientos recientes
        Core-->>Banco: Entrega la información disponible
        Banco->>Banco: Actualiza los datos de consulta
    end
```

La respuesta distingue el saldo contable del disponible e indica cuándo se calculó el disponible.

**Para revisar en el TO BE.** El Draw.io lleva cada consulta al Core. Aquí, siguiendo el C4, el ADR 0002 y el contrato de cuentas, el Banco atiende con datos preparados y los refresca por separado.

[Flujo AS IS y TO BE](../Diagramas%20de%20Flujo/Entregable%203%20-%20Flujos%20AS%20IS%20y%20TO%20BE%20final.drawio) · [C4](../Diagramas%20del%20C4/Entregable%203%20-%20C4.drawio) · [ADR de consultas](../../Anexos%20Cuarto%20Entregable/0002-consultas-desacopladas-del-core.md) · [Contrato de cuentas](../../Anexos%20Quinto%20Entregable/Sincrono/openapi-cuentas.yaml)
