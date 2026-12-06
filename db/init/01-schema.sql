CREATE TABLE public.best_times (
    exercise text PRIMARY KEY CHECK (exercise IN ('STOP', 'SLALOM')),
    best_seconds double precision NOT NULL
        CHECK (best_seconds > 0 AND best_seconds <= 90)
);
