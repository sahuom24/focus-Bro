# Privacy Policy for FocusBro

**Last Updated:** December 3, 2026  
**Effective Date:** November 24, 2026  
**Developers:** Tejashvi Kumawat & Om Sahu  
**App Package:** `com.focusbro.myapp`  
**Contact (Om Sahu):** `imsahuom@gmail.com`

FocusBro helps you stay focused without tracking you. **The app works 100% offline and collects or transmits zero personal or sensitive user data.**

---

## 1. Zero Data Collection & Third-Party Sharing

* **No personal or sensitive data collected off-device:** We do not collect, upload, store on remote servers, sell, or share any personal information, app usage history, messages, or device identifiers with third parties.
* **No internet access:** FocusBro does not declare `android.permission.INTERNET` and enforces `usesCleartextTraffic="false"`, making it technically impossible to transmit data off your phone.
* **No ads or trackers:** There are zero analytics SDKs, ad networks, or crash-reporting libraries in FocusBro.

---

## 2. Permissions & On-Device Data Access

All permissions operate strictly locally inside your device memory:

* **Accessibility Service (`BIND_ACCESSIBILITY_SERVICE`):**  
  Used strictly during an active focus session to check the foreground app package name and window class (so system security prompts stay accessible) and return you to FocusBro if an unselected app is opened.  
  * Never reads screen text, messages, passwords, or keystrokes (`canRetrieveWindowContent="false"`).  
  * Never blocks Android System Settings or uninstall screens.  
  * You can grant, decline, or turn this off anytime in Android System Settings.
* **Notifications & Do Not Disturb (`POST_NOTIFICATIONS`, `ACCESS_NOTIFICATION_POLICY`):**  
  Shows your ongoing timer and completion alerts, and optionally pauses Do Not Disturb during focus sessions (restoring it afterward) without reading your notifications.
* **Schedules & Boot Restore (`SCHEDULE_EXACT_ALARM`, `RECEIVE_BOOT_COMPLETED`):**  
  Starts your scheduled focus routines on time and restores active timers after your device restarts.
* **Installed Apps List (`LAUNCHER` query):**  
  Reads launcher app names locally so you can pick which apps stay available during focus (such as Phone, Messages, Calendar, or UPI). This list never leaves your phone.

---

## 3. Secure Data Handling, Retention & Deletion

* **Private Sandbox Isolation:** Your settings, focus bags, schedules, and session history are stored solely inside FocusBro's private Android sandbox (`Context.MODE_PRIVATE` `SharedPreferences`), protected by Android's OS-level app isolation so other apps cannot read them.
* **No Network Transmission or Backups:** Data never travels over any network. Cloud backups (`allowBackup="false"`) and device-to-device data extraction (`data_extraction_rules.xml`) are completely disabled.
* **Data Retention:** Focus history is capped locally on your device (up to the most recent 60 sessions) alongside your current preferences until you choose to delete them.
* **How to Delete Your Data:** You can permanently erase all app data anytime by tapping **Clear storage / Clear data** in Android Settings &rarr; Apps &rarr; FocusBro, or by uninstalling FocusBro.

---

## 4. Children's Privacy

FocusBro does not collect any personal or sensitive information from anyone, including children under 13.

---

## 5. Policy Updates & Contact

Any updates to this policy will be posted on this page with an updated date.

* **Developers:** Tejashvi Kumawat & Om Sahu (FocusBro)
* **Contact Email (Om Sahu):** [imsahuom@gmail.com](mailto:imsahuom@gmail.com)
* **GitHub:** [https://github.com/sahuom24/focus-Bro](https://github.com/sahuom24/focus-Bro)
