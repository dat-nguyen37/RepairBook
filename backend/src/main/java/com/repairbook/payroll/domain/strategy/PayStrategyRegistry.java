package com.repairbook.payroll.domain.strategy;

import com.repairbook.employee.domain.PayType;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Component
public class PayStrategyRegistry {

    private final Map<PayType, PayStrategy> strategies = new EnumMap<>(PayType.class);

    public PayStrategyRegistry(List<PayStrategy> strategyList) {
        for (PayStrategy strategy : strategyList) {
            strategies.put(strategy.supports(), strategy);
        }
    }

    public PayStrategy of(PayType payType) {
        PayStrategy strategy = strategies.get(payType);
        if (strategy == null) {
            throw new IllegalArgumentException("Không hỗ trợ kiểu trả lương: " + payType);
        }
        return strategy;
    }
}
