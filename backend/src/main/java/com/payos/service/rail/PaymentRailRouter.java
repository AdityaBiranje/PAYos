package com.payos.service.rail;

import com.payos.domain.enums.PaymentRail;
import com.payos.exception.PaymentRailException;
import org.springframework.stereotype.Service;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Service
public class PaymentRailRouter {

    private final Map<PaymentRail, PaymentRailProcessor> processorMap = new EnumMap<>(PaymentRail.class);

    public PaymentRailRouter(List<PaymentRailProcessor> processors) {
        for (PaymentRailProcessor processor : processors) {
            processorMap.put(processor.getRail(), processor);
        }
    }

    public PaymentRailProcessor getProcessor(PaymentRail rail) {
        PaymentRailProcessor processor = processorMap.get(rail);
        if (processor == null) {
            throw new PaymentRailException("No rail processor registered for rail: " + rail);
        }
        return processor;
    }
}
