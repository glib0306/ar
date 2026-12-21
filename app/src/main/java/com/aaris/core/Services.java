package com.aaris.core;

import android.content.Context;

import com.aaris.data.AppDatabase;
import com.aaris.data.KnowledgeSeeder;
import com.aaris.service.AuditService;
import com.aaris.service.AuthenticationService;
import com.aaris.service.BackupService;
import com.aaris.service.CropPlanningService;
import com.aaris.service.CropService;
import com.aaris.service.FieldService;
import com.aaris.service.IrrigationService;
import com.aaris.service.LivestockService;
import com.aaris.service.LocalAIService;
import com.aaris.service.ObservationService;
import com.aaris.service.PlantRecognitionService;
import com.aaris.service.SettingsService;
import com.aaris.service.SoilService;

import java.util.concurrent.CountDownLatch;

/** Holds the single instance of each local service (SRS section 14). */
public final class Services {
    private static volatile Services instance;

    public final AppDatabase db;
    public final Session session = new Session();
    public final SettingsService settings;
    public final AuditService audit;
    public final AuthenticationService auth;
    public final FieldService fields;
    public final CropService crops;
    public final CropPlanningService planning;
    public final ObservationService observations;
    public final LivestockService livestock;
    public final SoilService soil;
    public final IrrigationService irrigation;
    public final PlantRecognitionService recognition;
    public final LocalAIService assistant;
    public final BackupService backup;
    public final com.aaris.service.OpsService ops;
    public final com.aaris.service.FarmLogService logs;
    public final com.aaris.service.MapService maps;
    public final com.aaris.service.SceneService scenes;

    private final CountDownLatch ready = new CountDownLatch(1);
    private volatile String startupError;

    private Services(Context context) {
        db = AppDatabase.open(context);
        settings = new SettingsService(db);
        audit = new AuditService(db, session);
        auth = new AuthenticationService(db, session, audit);
        fields = new FieldService(db, session, audit);
        crops = new CropService(db, session, audit);
        planning = new CropPlanningService(db, session, audit);
        observations = new ObservationService(db, session, audit);
        livestock = new LivestockService(db, session, audit);
        soil = new SoilService(db, session, audit);
        irrigation = new IrrigationService(db, session, audit);
        recognition = new PlantRecognitionService(context, db, session, audit, settings);
        assistant = new LocalAIService(db, session, audit);
        ops = new com.aaris.service.OpsService(db, session, audit);
        logs = new com.aaris.service.FarmLogService(db, session, audit);
        maps = new com.aaris.service.MapService(context, db, session, audit, settings, fields);
        scenes = new com.aaris.service.SceneService(context, db, session, audit);
        backup = new BackupService(context, db, session, audit, () -> {
            recognition.unload();
            db.close();
        });
    }

    public static void init(Context context) {
        if (instance == null) {
            synchronized (Services.class) {
                if (instance == null) {
                    Services s = new Services(context.getApplicationContext());
                    instance = s;
                    Async.io(() -> {
                        try {
                            KnowledgeSeeder.seed(s.db, s.settings);
                            s.recognition.installBundled();
                        } catch (Exception e) {
                            s.startupError = "Database could not be prepared: " + e.getClass().getSimpleName();
                        } finally {
                            s.ready.countDown();
                        }
                    });
                }
            }
        }
    }

    public static Services get() {
        return instance;
    }

    /** Blocks a background thread until first-launch seeding has finished. Never call on the main thread. */
    public String awaitReady() {
        try {
            ready.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return startupError;
    }
}
