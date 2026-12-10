package app.personal.launcher;

import android.app.job.JobParameters;
import android.app.job.JobService;

/* loaded from: classes.dex */
public class FeedJobService extends JobService {
    @Override // android.app.job.JobService
    public boolean onStartJob(final JobParameters jobParameters) {
        FeedSync.runner.execute(new Runnable() { // from class: app.personal.launcher.FeedJobService.1
            @Override // java.lang.Runnable
            public void run() {
                try {
                    FeedSync.refreshAll(FeedJobService.this.getApplicationContext(), true);
                } finally {
                    FeedJobService.this.jobFinished(jobParameters, false);
                }
            }
        });
        return true;
    }

    @Override // android.app.job.JobService
    public boolean onStopJob(JobParameters jobParameters) {
        return true;
    }
}
