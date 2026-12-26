package mx.cimamarca.entrenamiento;

import android.annotation.TargetApi;
import android.content.Context;
import android.content.pm.PackageManager;
import android.health.connect.AggregateRecordsRequest;
import android.health.connect.AggregateRecordsResponse;
import android.health.connect.HealthConnectManager;
import android.health.connect.ReadRecordsRequestUsingFilters;
import android.health.connect.ReadRecordsResponse;
import android.health.connect.TimeInstantRangeFilter;
import android.health.connect.datatypes.ActiveCaloriesBurnedRecord;
import android.health.connect.datatypes.AggregationType;
import android.health.connect.datatypes.DistanceRecord;
import android.health.connect.datatypes.ExerciseSessionRecord;
import android.health.connect.datatypes.HeartRateRecord;
import android.health.connect.datatypes.Record;
import android.health.connect.datatypes.RestingHeartRateRecord;
import android.health.connect.datatypes.SleepSessionRecord;
import android.health.connect.datatypes.TotalCaloriesBurnedRecord;
import android.health.connect.datatypes.WeightRecord;
import android.health.connect.datatypes.units.Energy;
import android.health.connect.datatypes.units.Length;
import android.os.Build;
import android.os.OutcomeReceiver;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

/**
 * Lee Health Connect (integrado en Android 14+). Solo lectura, y solo lo que la app usa:
 * entrenamientos, distancia, calorias, pulso, pulso en reposo, peso y sueno.
 *
 * El camino es reloj -> su propia app (Mi Fitness, Garmin...) -> Health Connect -> aqui.
 * Clases con nombre en vez de lambdas o anonimas: ver la nota de MainActivity sobre d8.
 */
@TargetApi(34)
final class HealthReader implements Runnable {

    /** Permisos que se piden. Todos son de lectura. */
    static final String[] PERMISSIONS = {
        "android.permission.health.READ_EXERCISE",
        "android.permission.health.READ_DISTANCE",
        "android.permission.health.READ_TOTAL_CALORIES_BURNED",
        "android.permission.health.READ_ACTIVE_CALORIES_BURNED",
        "android.permission.health.READ_HEART_RATE",
        "android.permission.health.READ_RESTING_HEART_RATE",
        "android.permission.health.READ_WEIGHT",
        "android.permission.health.READ_SLEEP"
    };

    /** Segundos que se espera cada respuesta. */
    private static final long TIMEOUT_S = 15;

    private final MainActivity host;
    private final HealthConnectManager hc;
    private final int days;
    private final Executor direct = new DirectExecutor();

    /** Prepara la lectura de los últimos `days` días. */
    HealthReader(MainActivity host, int days) {
        this.host = host;
        this.days = days;
        this.hc = host.getSystemService(HealthConnectManager.class);
    }

    /** Dice si el teléfono trae Health Connect (Android 14 o más). */
    static boolean available(Context c) {
        return Build.VERSION.SDK_INT >= 34 && c.getSystemService(HealthConnectManager.class) != null;
    }

    /** Basta con uno de los dos principales: cada quien decide que comparte. */
    static boolean granted(Context c) {
        return has(c, PERMISSIONS[0]) || has(c, PERMISSIONS[7]);
    }

    /** Dice si ya se dio un permiso. */
    private static boolean has(Context c, String p) {
        return c.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED;
    }

    /** Junta sesiones, sueño, peso y pulso de los últimos días y los manda a la página en JSON. */
    @Override
    public void run() {
        try {
            Instant end = Instant.now();
            Instant start = end.minus(days, ChronoUnit.DAYS);
            JSONObject out = new JSONObject();

            // Entrenamientos, cada uno con su distancia, sus calorías y su pulso promedio.
            JSONArray sessions = new JSONArray();
            for (ExerciseSessionRecord r : read(ExerciseSessionRecord.class, start, end)) {
                Instant a = r.getStartTime();
                Instant b = r.getEndTime();
                if (!b.isAfter(a)) continue;
                JSONObject o = new JSONObject();
                o.put("type", r.getExerciseType());
                o.put("title", r.getTitle() == null ? "" : r.getTitle().toString());
                o.put("start", a.toEpochMilli());
                o.put("end", b.toEpochMilli());
                o.put("app", r.getMetadata().getDataOrigin().getPackageName());
                Length km = total(DistanceRecord.DISTANCE_TOTAL, a, b);
                Energy kcal = total(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL, a, b);
                if (kcal == null) kcal = total(TotalCaloriesBurnedRecord.ENERGY_TOTAL, a, b);
                Long hr = total(HeartRateRecord.BPM_AVG, a, b);
                o.put("km", km == null ? 0 : km.getInMeters() / 1000.0);
                o.put("kcal", kcal == null ? 0 : kcal.getInCalories() / 1000.0);
                o.put("hr", hr == null ? 0 : hr.longValue());
                sessions.put(o);
            }
            out.put("sessions", sessions);

            // Sueño: inicio, fin y minutos despierto entre medio.
            JSONArray sleep = new JSONArray();
            for (SleepSessionRecord r : read(SleepSessionRecord.class, start, end)) {
                long awake = 0;
                for (SleepSessionRecord.Stage s : r.getStages()) {
                    int t = s.getType();
                    if (t == SleepSessionRecord.StageType.STAGE_TYPE_AWAKE
                            || t == SleepSessionRecord.StageType.STAGE_TYPE_AWAKE_IN_BED
                            || t == SleepSessionRecord.StageType.STAGE_TYPE_AWAKE_OUT_OF_BED) {
                        awake += ChronoUnit.SECONDS.between(s.getStartTime(), s.getEndTime());
                    }
                }
                JSONObject o = new JSONObject();
                o.put("start", r.getStartTime().toEpochMilli());
                o.put("end", r.getEndTime().toEpochMilli());
                o.put("awake", awake / 60);
                sleep.put(o);
            }
            out.put("sleep", sleep);

            // Peso corporal.
            JSONArray weight = new JSONArray();
            for (WeightRecord r : read(WeightRecord.class, start, end)) {
                JSONObject o = new JSONObject();
                o.put("t", r.getTime().toEpochMilli());
                o.put("kg", r.getWeight().getInGrams() / 1000.0);
                weight.put(o);
            }
            out.put("weight", weight);

            // Pulso en reposo: basta el más reciente.
            List<RestingHeartRateRecord> rest = read(RestingHeartRateRecord.class, start, end);
            if (!rest.isEmpty()) out.put("rest", rest.get(rest.size() - 1).getBeatsPerMinute());

            host.sendToPage("hc", out.toString());
        } catch (Exception e) {
            host.sendToPage("hcError", "No se pudo leer Health Connect");
        }
    }

    /** Todas las paginas de un tipo; vacio si no hay permiso para el. */
    @SuppressWarnings("unchecked")
    private <T extends Record> List<T> read(Class<T> type, Instant start, Instant end) throws InterruptedException {
        List<T> all = new ArrayList<T>();
        long token = -1;
        do {
            ReadRecordsRequestUsingFilters.Builder<T> b = new ReadRecordsRequestUsingFilters.Builder<T>(type)
                .setTimeRangeFilter(new TimeInstantRangeFilter.Builder().setStartTime(start).setEndTime(end).build())
                .setPageSize(1000);
            // El orden y el token son excluyentes: el token ya lleva el orden.
            if (token == -1) b.setAscending(true); else b.setPageToken(token);
            Waiter w = new Waiter();
            try {
                hc.readRecords(b.build(), direct, w);
            } catch (SecurityException e) {
                return all;
            }
            ReadRecordsResponse<T> r = (ReadRecordsResponse<T>) w.await();
            if (r == null) return all;
            all.addAll(r.getRecords());
            token = r.getNextPageToken();
        } while (token != -1);
        return all;
    }

    /** Total o promedio de una medida entre dos horas; null si no hay permiso o dato. */
    @SuppressWarnings("unchecked")
    private <T> T total(AggregationType<T> what, Instant start, Instant end) throws InterruptedException {
        Waiter w = new Waiter();
        try {
            hc.aggregate(new AggregateRecordsRequest.Builder<T>(
                new TimeInstantRangeFilter.Builder().setStartTime(start).setEndTime(end).build())
                .addAggregationType(what).build(), direct, w);
        } catch (SecurityException e) {
            return null;
        }
        AggregateRecordsResponse<T> r = (AggregateRecordsResponse<T>) w.await();
        return r == null ? null : r.get(what);
    }

    /**
     * Convierte una respuesta asincrona en espera, porque esto ya corre en su propio hilo.
     * Implementa OutcomeReceiver SIN parametros a proposito: con ellos el javac del JDK 25
     * genera metodos puente que hacen tronar al d8 de build-tools 34.
     */
    @SuppressWarnings("rawtypes")
    static final class Waiter implements OutcomeReceiver {
        private final CountDownLatch done = new CountDownLatch(1);
        private volatile Object value;

        /** Llegó la respuesta. */
        @Override
        public void onResult(Object result) {
            value = result;
            done.countDown();
        }

        /** Falló: se deja el valor en null y se sigue. */
        @Override
        public void onError(Throwable error) {
            done.countDown();
        }

        /** Espera la respuesta; null si hubo error o tardó demasiado. */
        Object await() throws InterruptedException {
            done.await(TIMEOUT_S, TimeUnit.SECONDS);
            return value;
        }
    }

    /** Ejecuta la respuesta en el mismo hilo que la recibe. */
    static final class DirectExecutor implements Executor {
        @Override
        public void execute(Runnable r) {
            r.run();
        }
    }
}
