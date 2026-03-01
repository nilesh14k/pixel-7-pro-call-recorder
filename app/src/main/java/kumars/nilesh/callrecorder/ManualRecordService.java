package kumars.nilesh.callrecorder;

import android.app.Service;
import android.content.Intent;
import android.os.IBinder;

public class ManualRecordService extends Service {
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
