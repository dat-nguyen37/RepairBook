package com.repairbook.ticket.domain;

import java.util.EnumSet;
import java.util.Set;

/**
 * State pattern cho vòng đời phiếu sửa chữa (docs/01 mục 3.4 & docs/03 mục 3).
 */
public enum TicketStatus {
    NEW {
        @Override
        public Set<TicketStatus> allowedTransitions() {
            return EnumSet.of(ASSIGNED, IN_PROGRESS, CANCELLED);
        }
    },
    ASSIGNED {
        @Override
        public Set<TicketStatus> allowedTransitions() {
            return EnumSet.of(IN_PROGRESS, CANCELLED);
        }
    },
    IN_PROGRESS {
        @Override
        public Set<TicketStatus> allowedTransitions() {
            return EnumSet.of(COMPLETED, CANCELLED);
        }
    },
    COMPLETED {
        @Override
        public Set<TicketStatus> allowedTransitions() {
            return EnumSet.of(CLOSED, IN_PROGRESS);
        }
    },
    CLOSED {
        @Override
        public Set<TicketStatus> allowedTransitions() {
            return EnumSet.of(IN_PROGRESS);
        }
    },
    CANCELLED {
        @Override
        public Set<TicketStatus> allowedTransitions() {
            return EnumSet.noneOf(TicketStatus.class);
        }
    };

    public abstract Set<TicketStatus> allowedTransitions();

    public boolean canTransitionTo(TicketStatus target) {
        return target != null && allowedTransitions().contains(target);
    }

    public boolean isReopenTo(TicketStatus target) {
        return this == CLOSED && target == IN_PROGRESS;
    }

    public boolean isFinancialEditable() {
        return this != CLOSED && this != CANCELLED;
    }
}
