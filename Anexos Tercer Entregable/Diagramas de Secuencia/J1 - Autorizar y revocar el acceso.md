# J1. Autorizar y revocar el acceso

La empresa elige qué puede hacer ContaNube con sus cuentas y puede retirar ese permiso desde Banca Web Empresas.

```mermaid
sequenceDiagram
    actor Cliente as cliente Pyme
    participant ContaNube as ERP
    participant Banco as Banca Web Empresarial

    alt Vincular ContaNube
        Cliente->>ERP: Solicita conectar sus cuentas
        ERP-->>Cliente: Lo dirige al Banco
        Cliente->>Banco: Inicia sesión
        Banco->>Banco: Verifica facultades y vigencia del aliado
        Banco-->>Cliente: Muestra las cuentas y permisos disponibles
        Cliente->>Banco: Elige cuentas y concede el acceso
        Banco->>Banco: Guarda la autorización
        Banco-->>ERP: Devuelve la autorización
        ERP->>Banco: Solicita el acceso autorizado
        Banco-->>ERP: Entrega acceso temporal
        ERP-->>Cliente: Confirma la conexión
    else Revocar el acceso
        Cliente->>Banco: Inicia sesión y pide retirar el acceso
        Banco->>Banco: Verifica facultades y revoca el permiso
        Banco-->>Cliente: Confirma la revocación
        Note over ERP,Banco: El Banco bloquea nuevos accesos y avisos
    end
```

La empresa ingresa sus credenciales en el Banco. Tras revocar, el Banco conserva el seguimiento interno de los pagos ya enviados.

**Para revisar en el TO BE.** ContaNube aparece activando o actualizando la conexión antes de que el Banco confirme el cambio. Aquí el Banco guarda o revoca el permiso primero.

[Flujo AS IS y TO BE](../Diagramas%20de%20Flujo/Entregable%203%20-%20Flujos%20AS%20IS%20y%20TO%20BE%20final.drawio) · [C4](../Diagramas%20del%20C4/Entregable%203%20-%20C4.drawio) · [ADR de acceso delegado](../../Anexos%20Cuarto%20Entregable/0001-acceso-delegado-para-erp.md)
