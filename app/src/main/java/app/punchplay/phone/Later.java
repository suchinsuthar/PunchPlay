package app.punchplay.phone;

import android.app.job.JobParameters;
import android.app.job.JobService;

/** Android calls this now and then: a look whether the car is near, and whether papers are due. */
public final class Later extends JobService {
    @Override public boolean onStartJob(JobParameters p) { PhoneApp.phone().later(() -> jobFinished(p, false)); return true; }
    @Override public boolean onStopJob(JobParameters p) { return false; }
}
