package app.budilica;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.widget.Toast;

/** Prima rezultat instalacije ažuriranja od sustava. */
public class UpdateReceiver extends BroadcastReceiver {
    @Override
    @SuppressWarnings("deprecation")
    public void onReceive(Context c, Intent intent) {
        if (!Updater.ACTION_STATUS.equals(intent.getAction())) return;
        int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        switch (status) {
            case PackageInstaller.STATUS_PENDING_USER_ACTION: {
                // Androidov ekran "Želite li ažurirati ovu aplikaciju?"
                Intent confirm = intent.getParcelableExtra(Intent.EXTRA_INTENT);
                if (confirm != null) {
                    confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    try {
                        c.startActivity(confirm);
                    } catch (Exception e) {
                        Toast.makeText(c, L.t(R.string.update_failed, e.getMessage()), Toast.LENGTH_LONG).show();
                    }
                }
                break;
            }
            case PackageInstaller.STATUS_SUCCESS:
                // aplikacija je zamijenjena; MY_PACKAGE_REPLACED (BootReceiver) ponovno postavlja alarme
                break;
            case PackageInstaller.STATUS_FAILURE_ABORTED:
                Toast.makeText(c, L.t(R.string.update_cancelled), Toast.LENGTH_SHORT).show();
                break;
            case PackageInstaller.STATUS_FAILURE_CONFLICT:
            case PackageInstaller.STATUS_FAILURE_INCOMPATIBLE:
                Toast.makeText(c, L.t(R.string.update_signature), Toast.LENGTH_LONG).show();
                break;
            default: {
                String msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
                Toast.makeText(c, L.t(R.string.update_failed, msg != null ? msg : String.valueOf(status)),
                        Toast.LENGTH_LONG).show();
            }
        }
    }
}
