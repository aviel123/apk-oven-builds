# הבית שלנו — אפליקציית משימות משותפת

אפליקציית Android (Kotlin + Jetpack Compose) לניהול משק בית לשני אנשים,
עם סנכרון בזמן אמת דרך Firebase Firestore והתראות מקומיות כשבן/בת הזוג
מוסיף או מסמן משהו — **בלי Cloud Functions ובלי תוכנית בתשלום**.

## מסכים
| מסך | מה יש בו |
|---|---|
| משימות | משימות חד־פעמיות, סימון בוצע, מי הוסיף / מי ביצע |
| קניות | רשימת קניות משותפת, ניקוי מה שנקנה |
| חוזרות | משימות שחוזרות כל יום/שבוע/שבועיים/חודש, מודגשות באדום כשהגיע הזמן |
| סיכום | כמה משימות כל אחד ביצע ב-7/30/90 הימים האחרונים + פעילות אחרונה |

## הקמה — 3 דקות

### 1. Firebase (ללא google-services.json)
1. https://console.firebase.google.com → **Add project**.
2. **Add app → Android**, package name: `com.aviel.hometasks`.
   אין צורך להוריד את `google-services.json` — הפרויקט לא משתמש בו.
3. **Build → Firestore Database → Create database** (אזור `eur3` או `europe-west1`).
4. לשונית **Rules** → הדבק את `firestore.rules` → Publish.
5. **Build → Authentication → Sign-in method → Anonymous → Enable**.
6. פתח את `app/src/main/java/com/aviel/hometasks/FirebaseConfig.kt`
   ומלא 4 ערכים מ-**Project settings → General → Your apps**:

   | קבוע | איפה מוצאים |
   |---|---|
   | `PROJECT_ID` | Project ID |
   | `APPLICATION_ID` | App ID (`1:...:android:...`) |
   | `API_KEY` | Web API key (`AIza...`) |
   | `SENDER_ID` | Project number |

### 2. בנייה
אפשר לבנות מקומית / ב-IDE על המכשיר / ב-GitHub Actions —
אין תלות בפלאגין `google-services` ואין צורך ב-Secrets.
ב-GitHub Actions ה-APK מחכה בלשונית **Actions → Artifacts**.

### 3. בטלפונים
1. התקן את ה-APK על שני המכשירים.
2. **אתה**: הזן שם → "צור בית חדש" → יוצג קוד בן 6 תווים (למשל `K7M2QX`).
3. **שחר**: מזינה את השם שלה → "הצטרף לבית קיים" → מקלידה את הקוד.
4. כל אחד מקבל מזהה ייחודי וקבוע (`userId`) שנשמר על המכשיר. השם הוא
   רק תצוגה — אפשר לשנות אותו בלי לשבור כלום.
5. במסך **סיכום** מופיע מי מחובר לבית — ככה רואים שהחיבור הצליח.
6. אשרו את הרשאת ההתראות והוציאו את האפליקציה מאופטימיזציית סוללה.

## איך ההתראות עובדות
`SyncService` הוא foreground service שמחזיק listener פתוח ל-Firestore.
כשהצד השני כותב שינוי, ה-listener מקבל אותו תוך שנייה, בודק ש-`updatedBy`
אינו אתה, ומקפיץ התראה מקומית. יש התראה קבועה בעדיפות מינימלית
("מסונכרן") — זו דרישה של אנדרואיד לשירות ברקע; אפשר להסתיר אותה
בהגדרות ההתראות של האפליקציה.

## עלות
בשימוש של שני אנשים תישאר עמוק בתוך ה-Spark plan החינמי
(50,000 קריאות ו-20,000 כתיבות ליום).
