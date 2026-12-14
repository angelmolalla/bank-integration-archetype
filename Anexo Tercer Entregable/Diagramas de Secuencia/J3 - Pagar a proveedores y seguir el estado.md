# J3. Pagar a proveedores y seguir el estado

ContaNube registra la orden. La empresa puede consultar su estado desde que recibe el número del pago.

```mermaid
sequenceDiagram
    actor Creador as Cliente Pyme
    participant ContaNube as ERP
    participant Banco as Banca Web Empresarial
    participant Firma as DocuSign
    actor Aprobador as Aprobador Pyme
    participant Core as Core bancario

    Creador->>ERP: Prepara e inicia el pago
    ERP->>Banco: Envía la orden con una clave única
    Banco->>Banco: Revisa permisos y condiciones
    Banco-->>ERP: Devuelve el número del pago aceptado
    opt El Banco requiere aprobación
        Banco->>Firma: Solicita la firma del pago
        Firma-->>Aprobador: Envía el enlace por correo
        Aprobador->>Firma: Firma la orden
        Firma-->>Banco: Entrega la evidencia
        Banco->>Banco: Verifica la firma y las facultades
    end
    opt Orden autorizada y con permiso vigente
        alt El Core está disponible
            Banco->>Banco: Registra el intento de envío
            Banco->>Core: Solicita la transferencia
            alt Resultado claro
                Core-->>Banco: Informa el resultado
                Banco->>Banco: Guarda el estado final
            else Resultado incierto
                Banco->>Banco: Deja el pago en verificación
                Note over Banco,Core: Operaciones revisa la evidencia<br/>sin reenviar el pago
            end
        else El Core está en cierre nocturno
            Banco->>Banco: Aplica la regla de cierre
        end
    end
    ERP->>Banco: Consulta por número de pago
    Banco-->>ERP: Devuelve el estado más reciente
    ERP-->>Creador: Muestra el estado del pago
```

- **Registro y firmas.** Si el Banco rechaza el registro, informa el motivo. Si ContaNube repite la misma solicitud con la misma clave, recupera el mismo número. En pagos superiores a USD 10.000, quien aprueba es distinto de quien crea.
- **Cierre nocturno.** La espera de 23:00 a 01:30 requiere que Banca Pymes y Operaciones autoricen el diferimiento. Con esa opción deshabilitada, el Banco puede rechazar antes del registro una orden nueva lista para ejecutar.
- **Resultado incierto.** Operaciones actualiza el estado final cuando obtiene evidencia concluyente. El número de pago es del Banco y sirve para consultar el estado. El arquetipo simula la aprobación y prueba que perder la respuesta del Core después del débito conserva un solo débito.

**Para revisar en el TO BE.** Hay una flecha desde la solicitud de firma hasta el Core. Aquí el Banco envía la orden después de validar la firma requerida y comprobar la ventana de operación.

[Enunciado](../../Caso_Practico_Arquitecto_Integracion_APIs_Aspirante.pdf) · [Flujo AS IS y TO BE](../Diagramas%20de%20Flujo/Entregable%203%20-%20Flujos%20AS%20IS%20y%20TO%20BE%20final.drawio) · [ADR de aprobación](../../Anexos%20Cuarto%20Entregable/0003-aprobacion-de-pagos-con-docusign.md) · [ADR de cierre](../../Anexos%20Cuarto%20Entregable/0004-ejecucion-diferida-durante-cierre.md) · [ADR de verificación](../../Anexos%20Cuarto%20Entregable/0005-seguimiento-de-pagos-con-timeout.md) · [Contrato de pagos](../../Anexos%20Quinto%20Entregable/Sincrono/openapi-pagos.yaml) · [Arquetipo](../../Anexos%20Sexto%20Entregable/bi-msa-supplier-payment-cmd/README.md)
