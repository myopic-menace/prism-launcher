package app.personal.launcher;

import android.app.job.JobParameters;
import android.app.job.JobService;

public class FeedJobService extends JobService {
    private FeedSync.JobRequest active;
    @Override
    public boolean onStartJob(final JobParameters params) {
        // on the refresh workers, below the screen's priority (a bare thread would compete with it)
        final FeedSync.JobRequest request = new FeedSync.JobRequest();
        active = request;
        FeedSync.runner.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    FeedSync.refreshScheduled(getApplicationContext(), request);
                } finally {
                    LauncherApp.I.main.post(new Runnable() { public void run() {
                        if (active == request) { active = null; jobFinished(params, false); }
                    } });
                }
            }
        });
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        if (active != null) { FeedSync.cancelScheduled(active); active = null; }
        return true;
    }
}
