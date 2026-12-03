# Privacy Policy for FocusBro

**Last Updated:** December 3, 2026  
**Effective Date:** November 24, 2026  
**App Package:** `com.focusbro.myapp`  
**Contact:** `imsahuom@gmail.com`

FocusBro helps you stay focused without tracking you. **The app works 100% offline and collects zero personal data.**

---

## 1. Zero Data Collection (100% Offline)

* **No internet access:** FocusBro does not request `android.permission.INTERNET` and cannot send data off your device.
* **No personal data collected or shared:** We do not collect, store on servers, sell, or share any personal information, app usage history, messages, or device identifiers.
* **No ads or trackers:** There are zero analytics SDKs, ad networks, or crash-reporting libraries in FocusBro.

---

## 2. Permissions & How They Are Used

FocusBro only requests permissions needed for core focus features, all processed locally on your device:

* **Accessibility Service (`BIND_ACCESSIBILITY_SERVICE`):**  
  Used strictly while a focus session is active to check the foreground app package and window class (so system security prompts stay accessible) and redirect you back to FocusBro if an unselected app is opened.  
  * Never reads screen text, messages, passwords, or keystrokes (`canRetrieveWindowContent="false"`).  
  * Never blocks Android System Settings or uninstall screens.  
  * You can grant, decline, or turn this off anytime in Android System Settings.
* **Notifications & Do Not Disturb (`POST_NOTIFICATIONS`, `ACCESS_NOTIFICATION_POLICY`):**  
  Shows your ongoing timer and completion alerts, and optionally pauses Do Not Disturb during focus sessions (restoring it afterward) without reading your notifications.
* **Schedules & Boot Restore (`SCHEDULE_EXACT_ALARM`, `RECEIVE_BOOT_COMPLETED`):**  
  Starts your scheduled focus routines on time and restores active timers after your device restarts.
* **Installed Apps List (`LAUNCHER` query):**  
  Lists launcher apps locally so you can pick which apps stay available during focus (such as Phone, Messages, Calendar, or UPI). This list never leaves your phone.

---

## 3. On-Device Storage & Deletion

* Your settings, focus bags, schedules, and session stats stay inside the app's private local storage (`SharedPreferences`).
* Cloud backup and device transfer are disabled (`allowBackup="false"`).
* Clear app storage in Android Settings or uninstall FocusBro anytime to erase all data.

---

## 4. Children's Privacy

FocusBro collects no personal data from anyone, including children under 13.

---

## 5. Policy Updates & Contact

Any updates to this policy will be posted on this page with an updated date.

* **Email:** [imsahuom@gmail.com](mailto:imsahuom@gmail.com)
* **GitHub:** [https://github.com/sahuom24/focus-Bro](https://github.com/sahuom24/focus-Bro)
