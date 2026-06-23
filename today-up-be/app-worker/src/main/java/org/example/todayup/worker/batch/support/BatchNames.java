package org.example.todayup.worker.batch.support;

public final class BatchNames {

    private BatchNames() {
    }

    public static final class Jobs {

        private Jobs() {
        }

        public static final String STARTUP_CHAINED_FORECAST_JOB = "startupChainedForecastJob";
        public static final String SCHEDULED_CHAINED_FORECAST_JOB = "scheduledChainedForecastJob";
        public static final String SCHEDULED_ULTRA_SHORT_FORECAST_JOB = "scheduledUltraShortForecastJob";
    }

    public static final class Steps {

        private Steps() {
        }

        public static final String STARTUP_SHORT_FORECAST_STEP = "startupShortForecastStep";
        public static final String SCHEDULED_SHORT_FORECAST_STEP = "scheduledShortForecastStep";
        public static final String STARTUP_ULTRA_SHORT_FORECAST_STEP = "startupUltraShortForecastStep";
        public static final String SCHEDULED_ULTRA_SHORT_FORECAST_STEP = "scheduledUltraShortForecastStep";
        public static final String STARTUP_MOUNTAIN_FORECAST_STEP = "startupMountainForecastStep";
        public static final String SCHEDULED_MOUNTAIN_FORECAST_STEP = "scheduledMountainForecastStep";
        public static final String STARTUP_MIDTERM_FORECAST_STEP = "startupMidtermForecastStep";
        public static final String SCHEDULED_MIDTERM_FORECAST_STEP = "scheduledMidtermForecastStep";
    }
}
