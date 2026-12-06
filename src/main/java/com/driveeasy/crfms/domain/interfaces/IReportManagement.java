package com.driveeasy.crfms.domain.interfaces;

import java.util.Map;

public interface IReportManagement {
    /**
     * @param branchId restrict every figure to this branch, or {@code null} for the whole company
     */
    Map<String, Object> buildAnalyticsReport(Long branchId);

    String exportCsvReport(Long branchId);

    default Map<String, Object> buildAnalyticsReport() { return buildAnalyticsReport(null); }

    default String exportCsvReport() { return exportCsvReport(null); }
}
