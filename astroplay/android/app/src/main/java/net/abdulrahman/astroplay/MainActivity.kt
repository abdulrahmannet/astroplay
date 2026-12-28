package net.abdulrahman.astroplay

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions

class MainActivity : ComponentActivity() {
    private val scan = registerForActivityResult(ScanContract()) { r ->
        val text = r.contents ?: return@registerForActivityResult
        val p = PairingParser.parse(text)
        if (p == null) {
            Toast.makeText(this, S.t("bad_qr"), Toast.LENGTH_LONG).show()
        } else {
            Settings.pairing = p; Settings.save()
            Link.connect(p, Settings.connMode == "usb")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { AstroPlayTheme { Root(onScan = ::launchScan) } }
    }

    private fun launchScan() {
        scan.launch(
            ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE).setPrompt(S.t("scan_prompt")).setBeepEnabled(false).setOrientationLocked(false),
        )
    }

    override fun onPause() {
        super.onPause()
        ActiveMixer.m?.releaseAll()          // never leave a finger "stuck" on a button after leaving the app
        Link.submit(PadSnapshot())
    }
}
