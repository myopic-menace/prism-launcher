package app.personal.launcher;

import android.app.job.JobParameters;
import android.app.job.JobService;

public class FeedJobService extends JobService {
    @Override
    public boolean onStartJob(final JobParameters params) {
        // on the refresh workers, below the screen's priority (a bare thread would compete with it)
        FeedSync.runner.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    FeedSync.refreshAll(getApplicationContext(), true);
                } finally {
                    jobFinished(params, false);
                }
            }
        });
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return true;
    }
}
