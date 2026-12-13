package ec.bancointernacional.integraciones.pagos.dao.impl;

import ec.bancointernacional.integraciones.pagos.dao.PaymentDao;
import ec.bancointernacional.integraciones.pagos.domain.Payment;
import ec.bancointernacional.integraciones.pagos.domain.Payment.Owner;
import ec.bancointernacional.integraciones.pagos.domain.Payment.State;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcPaymentDao implements PaymentDao {

    private final JdbcTemplate jdbc;

    public JdbcPaymentDao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void insert(Payment p, String key) {
        var order = p.instruction();
        jdbc.update("""
                INSERT INTO supplier_payment (
                    payment_id, partner_id, company_id, creator_id, idempotency_key,
                    source_account_id, destination_type, account_number, bank_code, amount_minor, currency,
                    reference, status, created_at, updated_at, earliest_execution_at, correlation_id
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, p.id().toString(), p.owner().partner(), p.owner().company(), p.creator(), key,
                order.sourceAccountId(), order.type().name(), order.accountNumber(), order.bankCode(),
                order.amountMinor(), order.currency(), order.reference(), p.state().name(),
                sqlTime(p.createdAt()), sqlTime(p.updatedAt()), sqlTime(p.earliestExecutionAt()), p.correlationId());
    }

    @Override
    public Optional<Payment> findByKey(Owner owner, String key) {
        return jdbc.query("""
                SELECT * FROM supplier_payment WHERE partner_id = ? AND company_id = ? AND idempotency_key = ?
                """, JdbcPaymentDao::map, owner.partner(), owner.company(), key).stream().findFirst();
    }

    @Override
    public Optional<Payment> find(UUID id) {
        return jdbc.query("SELECT * FROM supplier_payment WHERE payment_id = ?", JdbcPaymentDao::map, id.toString())
                .stream().findFirst();
    }

    @Override
    public Optional<Payment> next(Instant now) {
        return jdbc.query("""
                SELECT * FROM supplier_payment
                WHERE status = 'LISTO_PARA_ENVIO'
                   OR (status = 'EN_ESPERA_DE_VENTANA' AND earliest_execution_at <= ?)
                ORDER BY created_at, payment_id OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY
                """, JdbcPaymentDao::map, sqlTime(now)).stream().findFirst();
    }

    @Override
    public boolean approve(UUID id, String approver, State target, Instant now, Instant opening) {
        return jdbc.update("""
                UPDATE supplier_payment SET status = ?, approver_id = ?, updated_at = ?, earliest_execution_at = ?
                WHERE payment_id = ? AND status = 'PENDIENTE_FIRMA' AND creator_id <> ?
                """, target.name(), approver, sqlTime(now), sqlTime(opening), id.toString(), approver) == 1;
    }

    @Override
    public boolean claim(Payment payment, Instant now, Instant deadline) {
        return jdbc.update("""
                UPDATE supplier_payment
                SET status = 'EN_PROCESO', updated_at = ?, earliest_execution_at = NULL, attempt_deadline = ?
                WHERE payment_id = ? AND status = ?
                  AND (earliest_execution_at IS NULL OR earliest_execution_at <= ?)
                """, sqlTime(now), sqlTime(deadline), payment.id().toString(), payment.state().name(), sqlTime(now)) == 1;
    }

    @Override
    public void waitForWindow(UUID id, State from, Instant now, Instant opening) {
        jdbc.update("""
                UPDATE supplier_payment SET status = 'EN_ESPERA_DE_VENTANA', updated_at = ?,
                    earliest_execution_at = ?, attempt_deadline = NULL
                WHERE payment_id = ? AND status = ?
                """, sqlTime(now), sqlTime(opening), id.toString(), from.name());
    }

    @Override
    public boolean finish(UUID id, State from, State target, Instant now, UUID receipt, String evidence) {
        return jdbc.update("""
                UPDATE supplier_payment SET status = ?, updated_at = ?, attempt_deadline = NULL,
                    core_receipt = ?, resolution_evidence = ?
                WHERE payment_id = ? AND status = ?
                """, target.name(), sqlTime(now), receipt == null ? null : receipt.toString(),
                evidence, id.toString(), from.name()) == 1;
    }

    @Override
    public int recoverUncertainAttempts(Instant now) {
        return jdbc.update("""
                UPDATE supplier_payment SET status = 'EN_VERIFICACION', updated_at = ?, attempt_deadline = NULL
                WHERE status = 'EN_PROCESO' AND attempt_deadline <= ?
                """, sqlTime(now), sqlTime(now));
    }

    private static Payment map(ResultSet row, int number) throws SQLException {
        var instruction = new Payment.Instruction(
                row.getString("source_account_id"), Payment.Destination.valueOf(row.getString("destination_type")),
                row.getString("account_number"), row.getString("bank_code"), row.getLong("amount_minor"),
                row.getString("currency"), row.getString("reference"));
        return new Payment(UUID.fromString(row.getString("payment_id")),
                new Owner(row.getString("partner_id"), row.getString("company_id")),
                row.getString("creator_id"), instruction, State.valueOf(row.getString("status")),
                instant(row, "created_at"), instant(row, "updated_at"), instant(row, "earliest_execution_at"),
                row.getString("correlation_id"));
    }

    private static Instant instant(ResultSet row, String column) throws SQLException {
        var value = row.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }

    private static OffsetDateTime sqlTime(Instant value) {
        return value == null ? null : value.atOffset(ZoneOffset.UTC);
    }
}
