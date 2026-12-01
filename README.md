# Deftero Alarm 📻

Ξυπνητήρι για Android που την ώρα αφύπνισης παίζει **live το Δεύτερο Πρόγραμμα της ΕΡΤ**
(`https://radiostreaming.ert.gr/ert-deftero`).

Η εφαρμογή είναι στα αγγλικά.

## Τι κάνει

| | |
|---|---|
| Toggle | Ενεργό / ανενεργό, με αντίστροφη μέτρηση «Waking up in 7 hours and 23 minutes» |
| Ώρα & ημέρες | Επιλογή ώρας (24ωρο) και ημερών· «Once» κλείνει μόνο του μετά |
| WiFi | Αν **δεν υπάρχει internet**: ανοίγει το WiFi (αν είναι κλειστό) και περιμένει. Κενό πεδίο → όποιο γνωστό δίκτυο. Με όνομα → συνδέεται σε αυτό (αν σε 1 λεπτό δεν τα καταφέρει, δέχεται όποιο άλλο έχει internet) |
| Ένταση | Γραμμικά **0% → 85% σε 10 λεπτά**, από τη στιγμή που ακουστεί ήχος. Το κανάλι «Ξυπνητήρι» του κινητού πάει στο max και επανέρχεται μετά |
| Εφεδρικό | Αν σε **2 λεπτά** δεν παίζει το stream → ο ήχος ξυπνητηριού του κινητού (ή ένα ενσωματωμένο απαλό «ντιν-νταν») με το ίδιο fade-in. Αν κοπεί το stream ενώ παίζει, ξαναδοκιμάζει 3 φορές |
| Stop | Στην οθόνη αφύπνισης (ανοίγει και πάνω από την κλειδαριά), στην ειδοποίηση και στην κεντρική οθόνη. Σβήνει μόνο του μετά από 1 ώρα |
| Στατιστικά | `stats.json` με κάθε ξύπνημα· στην εφαρμογή: μέσος όρος, τελευταίο, γράφημα και «Share JSON» |

## Build & εγκατάσταση

1. Android Studio (Ladybug ή νεότερο) → **Open** → τον φάκελο `DefteroAlarm`.
2. Περίμενε το Gradle sync.
3. Σύνδεσε το κινητό με USB debugging και πάτα **Run ▶**,
   ή **Build → Build APK(s)** και πέρασε το `app/build/outputs/apk/debug/app-debug.apk` στο κινητό.

## Πρώτη φορά

Η κάρτα «SETUP NEEDED» δείχνει ό,τι λείπει. Πάτα «Open» σε καθένα:
- **Άδεια τοποθεσίας** – το Android την απαιτεί για να βλέπει ονόματα WiFi.
- **Ειδοποιήσεις** και **ειδοποιήσεις πλήρους οθόνης** (Android 14+).
- **Βελτιστοποίηση μπαταρίας** → εξαίρεση. Σε Xiaomi/Huawei/Samsung δες και το «Autostart» / «Μη περιορισμένη μπαταρία».

Μετά πάτα **Test now** (δεν μετράει στα στατιστικά).

## Γιατί targetSdk 28

Από Android 10 και μετά, εφαρμογές που στοχεύουν νεότερο Android **δεν μπορούν** να ανοίξουν
το WiFi ή να συνδεθούν σιωπηλά σε αποθηκευμένο δίκτυο. Με `targetSdk = 28` το επιτρέπει ακόμα.
Συνέπειες:
- Δεν μπορεί να ανέβει στο Play Store (για προσωπική χρήση δεν πειράζει).
- Στην εγκατάσταση/πρώτο άνοιγμα μπορεί να δεις «Η εφαρμογή δημιουργήθηκε για παλαιότερη έκδοση Android» ή προειδοποίηση του Play Protect → «Εγκατάσταση οπωσδήποτε» / OK.
- Η σύνδεση σε **συγκεκριμένο** δίκτυο δουλεύει μόνο αν είναι ήδη αποθηκευμένο στο κινητό. Το όνομα είναι case-sensitive. Σε μερικές πολύ νέες εκδόσεις Android ο κατασκευαστής μπορεί να το αγνοήσει· τότε το κινητό συνδέεται ούτως ή άλλως στο γνωστό δίκτυο που βρει.

## Το stats.json

Βρίσκεται στο `/data/data/gr.deftero.alarm/files/stats.json` (το παίρνεις με «Share JSON»).

```json
{
  "version": 1,
  "summary": {
    "count": 12,
    "avgSecondsToDismiss": 263,
    "medianSecondsToDismiss": 240,
    "lastSecondsToDismiss": 198,
    "radioCount": 11,
    "fallbackCount": 1,
    "avgSecondsToDismissByWeekday": { "Monday": 310, "Tuesday": 220 }
  },
  "events": [
    {
      "scheduledFor": "2026-10-29T07:00:00+02:00",
      "firedAt": "2026-10-29T07:00:00+02:00",
      "weekday": "Thursday",
      "internetAtStart": false,
      "wifiWasEnabled": false,
      "wifiTurnedOn": true,
      "ssidWanted": "",
      "secondsToNetwork": 9,
      "ssidConnected": "MyHome",
      "secondsToAudio": 12,
      "firstSource": "radio",
      "dismissedAt": "2026-10-29T07:03:30+02:00",
      "secondsToDismiss": 210,
      "secondsListened": 198,
      "volumePercentAtDismiss": 28,
      "sourceAtDismiss": "radio",
      "dismissedVia": "app"
    }
  ]
}
```

- `secondsToDismiss`: από τη στιγμή που χτύπησε μέχρι το «Stop» (το κύριο στατιστικό).
- `secondsListened`: πόση ώρα ακουγόταν ήχος.
- `dismissedVia`: `app`, `notification`, `timeout` (1 ώρα).

## Αλλαγές που ίσως θες

Όλα στην αρχή του `AlarmService.kt`:
`STREAM_URL`, `RAMP_MS` (10΄), `MAX_VOLUME` (0.85), `FALLBACK_AFTER_MS` (2΄), `AUTO_STOP_MS` (1 ώρα).
