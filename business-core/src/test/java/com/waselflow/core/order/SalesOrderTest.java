package com.waselflow.core.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.waselflow.common.error.BusinessRuleException;
import com.waselflow.common.tenant.Actor;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SalesOrderTest {

    private static final Instant NOW = Instant.parse("2026-11-29T10:00:00Z");
    private final Actor actor = new Actor(UUID.randomUUID(), "user-1");

    @Test
    void draftStartsEmptyWithZeroTotals() {
        SalesOrder order = draft();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.DRAFT);
        assertThat(order.getTotal()).isEqualByComparingTo("0");
        assertThat(order.getCurrency()).isEqualTo("MAD");
    }

    @Test
    void editReplacesLinesAndRecomputesTotals() {
        SalesOrder order = draft();
        order.edit(order.getCustomerId(), "n", List.of(line("100.00", 2, "20"), line("10.00", 1, "0")), NOW);
        assertThat(order.getLines()).hasSize(2);
        assertThat(order.getLines().get(1).getPosition()).isEqualTo(2);
        assertThat(order.getSubtotal()).isEqualByComparingTo("210.00");
        assertThat(order.getTaxTotal()).isEqualByComparingTo("40.00");
        assertThat(order.getTotal()).isEqualByComparingTo("250.00");

        order.edit(order.getCustomerId(), "n", List.of(line("5.00", 1, "10")), NOW);
        assertThat(order.getLines()).hasSize(1);
        assertThat(order.getTotal()).isEqualByComparingTo("5.50");
    }

    @Test
    void cannotConfirmEmptyOrder() {
        assertThatThrownBy(() -> draft().confirm(NOW))
                .isInstanceOf(BusinessRuleException.class)
                .extracting(e -> ((BusinessRuleException) e).code()).isEqualTo("order_has_no_lines");
    }

    @Test
    void confirmedOrderIsNotEditable() {
        SalesOrder order = confirmed();
        assertThat(order.getConfirmedAt()).isEqualTo(NOW);
        assertThatThrownBy(() -> order.edit(order.getCustomerId(), null, List.of(line("1", 1, "0")), NOW))
                .extracting(e -> ((BusinessRuleException) e).code()).isEqualTo("order_not_editable");
        assertThatThrownBy(() -> order.confirm(NOW))
                .extracting(e -> ((BusinessRuleException) e).code()).isEqualTo("order_not_draft");
    }

    @Test
    void cancellingDraftNeedsNoReasonAndIsSilent() {
        SalesOrder order = draft();
        assertThat(order.cancel(null, NOW)).isFalse();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
    }

    @Test
    void cancellingConfirmedOrderRequiresReason() {
        SalesOrder order = confirmed();
        assertThatThrownBy(() -> order.cancel(" ", NOW))
                .extracting(e -> ((BusinessRuleException) e).code()).isEqualTo("cancel_reason_required");
        assertThat(order.cancel("Customer changed mind", NOW)).isTrue();
        assertThat(order.getCancelReason()).isEqualTo("Customer changed mind");
    }

    @Test
    void fulfillOnlyFromConfirmedAndFinalStatesAreFinal() {
        SalesOrder draft = draft();
        assertThatThrownBy(() -> draft.fulfill(NOW))
                .extracting(e -> ((BusinessRuleException) e).code()).isEqualTo("order_not_confirmed");

        SalesOrder order = confirmed();
        order.fulfill(NOW);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.FULFILLED);
        assertThatThrownBy(() -> order.cancel("late", NOW))
                .extracting(e -> ((BusinessRuleException) e).code()).isEqualTo("order_not_cancellable");
    }

    @Test
    void confirmedEventCarriesLineSnapshots() {
        SalesOrder order = confirmed();
        var event = order.toConfirmedEvent(null);
        assertThat(event.orderNumber()).isEqualTo("SO-2026-000001");
        assertThat(event.lines()).hasSize(1);
        assertThat(event.total()).isEqualByComparingTo(order.getTotal());
    }

    private SalesOrder draft() {
        return SalesOrder.draft(actor, "SO-2026-000001", UUID.randomUUID(), null, NOW);
    }

    private SalesOrder confirmed() {
        SalesOrder order = draft();
        order.edit(order.getCustomerId(), null, List.of(line("100.00", 1, "20")), NOW);
        order.confirm(NOW);
        return order;
    }

    private static PricedLine line(String price, int qty, String vat) {
        return PricedLine.of(UUID.randomUUID(), "SKU", "Item", qty, new BigDecimal(price), BigDecimal.ZERO,
                new BigDecimal(vat));
    }
}
