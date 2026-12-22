package com.repairbook.ticket.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TicketStatusTest {

    @Test
    void enforcesValidTransitionsAndBlocksInvalidOnes() {
        assertThat(TicketStatus.NEW.canTransitionTo(TicketStatus.ASSIGNED)).isTrue();
        assertThat(TicketStatus.NEW.canTransitionTo(TicketStatus.IN_PROGRESS)).isTrue();
        assertThat(TicketStatus.NEW.canTransitionTo(TicketStatus.CANCELLED)).isTrue();
        assertThat(TicketStatus.NEW.canTransitionTo(TicketStatus.COMPLETED)).isFalse();
        assertThat(TicketStatus.NEW.canTransitionTo(TicketStatus.CLOSED)).isFalse();

        assertThat(TicketStatus.ASSIGNED.canTransitionTo(TicketStatus.IN_PROGRESS)).isTrue();
        assertThat(TicketStatus.ASSIGNED.canTransitionTo(TicketStatus.COMPLETED)).isFalse();

        assertThat(TicketStatus.IN_PROGRESS.canTransitionTo(TicketStatus.COMPLETED)).isTrue();
        assertThat(TicketStatus.IN_PROGRESS.canTransitionTo(TicketStatus.CLOSED)).isFalse();

        assertThat(TicketStatus.COMPLETED.canTransitionTo(TicketStatus.CLOSED)).isTrue();
        assertThat(TicketStatus.COMPLETED.canTransitionTo(TicketStatus.CANCELLED)).isFalse();

        assertThat(TicketStatus.CLOSED.canTransitionTo(TicketStatus.IN_PROGRESS)).isTrue();
        assertThat(TicketStatus.CLOSED.isReopenTo(TicketStatus.IN_PROGRESS)).isTrue();
        assertThat(TicketStatus.CLOSED.isFinancialEditable()).isFalse();

        assertThat(TicketStatus.CANCELLED.allowedTransitions()).isEmpty();
        assertThat(TicketStatus.CANCELLED.isFinancialEditable()).isFalse();
    }
}
