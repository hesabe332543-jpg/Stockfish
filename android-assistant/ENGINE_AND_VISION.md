# مساعد الشطرنج للأندرويد — حالة التطوير

هذا الفرع يضيف تطبيق Android Java إلى Stockfish. التشغيل محلي ولا يعتمد على API أو نموذج سحابي.

## الموجود في التطبيق

- الحد الأدنى Android 9 / API 28.
- نافذة عائمة عربية قابلة للسحب والتصغير والإخفاء إلى فقاعة.
- اختيار لون اللعب، ومستويات Stockfish، وتحليل وضعية FEN.
- غلاف Java لتشغيل Stockfish من ملف ARM المطابق لمعمارية الهاتف والتواصل عبر UCI.
- خدمة إمكانية وصول يفعّلها المستخدم بنفسه، لقراءة النصوص المتاحة في اللعبة وإرسال نقرات أو إيماءات سحب.
- التقاط الشاشة بعد موافقة Android الصريحة، مع إشعار foreground ظاهر.
- معايرة الرقعة بأربع زوايا (أعلى يسار، أعلى يمين، أسفل يمين، أسفل يسار)، واستخدام تحويل منظور لحساب مراكز المربعات للنقر وأخذ العينات البصرية.
- أخذ عينات بسيطة من مركز كل مربع من المربعات الـ64 واستخراج متوسط الإضاءة، تباين الإضاءة، التشبع، وكثافة الحواف.
- اختبارات أولية لصيغة FEN والتحويل المنظوري.

## ما أُنجز اعتماداً على صور المستخدم

أضيف الملف `vision/reference-catalog.json` لتسجيل الفئات المرئية التي ظهرت في الصور المرسلة: قطع Staunton منفصلة، رقعة بداية من الأعلى، رقعة خشبية أثناء اللعب بزاوية مائلة، قطعة حصان أثناء التحريك مع حجب اليد، شطرنج حلوى ملون، ألعاب فانتازيا/سحر ثلاثية الأبعاد، رقعة voxel، ورقعة خلايا سداسية.

هذا الملف **فهرس مرجعي وليس مجموعة تدريب**. الصور الحالية متنوعة ومفيدة لتحديد نطاق المشكلة، لكنها لا تحتوي على شروح دقيقة لكل مربع أو FEN موثوق لكل لقطة، لذلك لا يصح اعتبارها بيانات كافية لتدريب مصنف قطع. لم تُضمّن الصور نفسها في مستودع المشروع.

## حالة الرؤية حالياً — مهمة

ما ينفذه `BoardFrameAnalyzer` حالياً:
1. يستخدم زوايا الرقعة الأربع التي يحددها المستخدم.
2. يحوّل مراكز شبكة 8×8 إلى نقاط ضمن صورة الشاشة حتى مع المنظور المائل.
3. يأخذ عينة صغيرة من كل مربع ويحسب ميزات بصرية بسيطة.
4. يعرض حالة أخذ العينات في النافذة العائمة.

ما **لا** ينفذه بعد:
- لا يحدد حدود الرقعة تلقائياً من لقطة الشاشة.
- لا يصنف المربع إلى ملك أو ملكة أو قلعة أو فيل أو حصان أو جندي.
- لا يميز الأبيض والأسود تلقائياً من صورة اللعبة.
- لا يحوّل عينة الصورة إلى FEN.
- لا يتعرف على مؤشرات الاختيار أو النقلات المسموحة أو المؤثرات الرسومية.

لذلك لا نرسل ميزات الصورة إلى Stockfish كأنها وضعية صحيحة. لا يقبل المحرك حالياً إلا FEN كاملة وصحيحة تظهر في نصوص/أوصاف إمكانية الوصول. هذا القفل مقصود لمنع تنفيذ نقلة بناءً على تخمين بصري.

## المسار التالي لبناء الرؤية

1. إضافة بيانات تعليم حقيقية: لقطات من ألعاب فعلية مع حدود الرقعة الأربع، اتجاه الرقعة، ووسم كل مربع بنوع القطعة أو EMPTY، مع FEN أو سجل النقلات للتحقق.
2. بناء كاشف للرقعة والمنظور، ثم تصحيح المنظور إلى شبكة 8×8.
3. تدريب/إضافة مصنف خفيف لتمييز EMPTY وقطع الشطرنج الستة مع اللونين، وتقييمه على صور لم تظهر في التدريب.
4. مقارنة صورتين متتاليتين لاكتشاف القطعة التي تحركت، مع رفض الإطارات التي تحجبها يد أو مؤثرات أو حركة انتقالية.
5. إنشاء FEN والتحقق من قانونية الوضعية قبل إرسالها إلى Stockfish.
6. لا يبدأ اللمس إلا عندما تكون الوضعية حديثة وموثوقة، واللون الصحيح دوره، والمعايرة صالحة، وإمكانية الوصول مفعّلة.
7. بعد اللمس، ينتظر التطبيق تحديث الوضعية. إذا لم يتغير الوضع كما هو متوقع، يوقف التنفيذ.

## دعم 2D و3D والألعاب الخاصة

- الشطرنج التقليدي 2D هو الهدف الأول؛ فهو الأكثر قابلية للتحديد والتحقق.
- الشطرنج التقليدي 3D يحتاج إلى تصحيح منظور جيد وإلى فصل القطع عن الظلال والمؤثرات.
- القطع ذات الأشكال الغريبة، مثل الحلوى أو المجسمات السحرية، تحتاج أمثلة فعلية كثيرة ووسوماً توضح أي شكل يقابل أي قطعة شطرنج.
- خلايا سداسية أو وحدات بقدرات خاصة قد تعني لعبة بقواعد مختلفة. لا يمكن التعامل معها كأنها شطرنج قياسي بمجرد تغيير شكل القطع؛ يلزم محرك قواعد/مكيّف مستقل.

## اللمس والتحكم

تستخدم خدمة إمكانية الوصول `dispatchGesture` لإرسال ضغط أو سحب بعد تفعيل الخدمة من إعدادات Android. لا توجد محاولة لتجاوز حماية اللعبة أو لمس الشاشة دون إذن. إحداثيات النقلة تُحسب من معايرة الزوايا الأربع. هذه الإمكانية لم تُختبر على هاتف فعلي أو على الألعاب المذكورة بعد.

## العقل وملف NNUE

المحرك هو Stockfish من كود C++ في `src/`، ويعمل محلياً عبر UCI. اسم الشبكة المحدد في مصدر هذا الفرع هو `nn-6abd563d6cfa.nnue`. حجمها الموثق في سجل شبكة Stockfish هو 138,360,528 بايت (نحو 138.4 MB أو 132 MiB). لا تخلط حجم الشبكة مع ذاكرة RAM التي يخصصها المحرك؛ إعدادات Hash الحالية 48/64/96 MB.

يحتاج التطبيق إلى مساحة إضافية لملفات المحرك والشبكة. ينسخ التطبيق الشبكة إلى مجلد خاص عند أول تشغيل كي يستطيع المحرك فتحها.

## البناء والاختبار

يوجد سير عمل GitHub Actions يدوي فقط في `.github/workflows/android-assistant.yml`. يبني نسختي ARM64 وARMv7، ويضم شبكة NNUE ويشغّل اختبارات FEN ثم يجمع APK debug.

**لم يتم التحقق من نجاح بناء APK أو تثبيته على هاتف حقيقي بعد هذه التعديلات.** يعرض سجل Actions السابق 11 محاولة بناء انتهت بالفشل قبل اكتمال هذه الجولة من التطوير. في أحدث سجل فشل ظهر خطأ ترجمة لأن `ScreenCaptureService` لم تكن موجودة في ذلك الالتزام القديم؛ الملف موجود الآن في فرع التطوير، لكن لم تُنفذ إعادة بناء جديدة للتأكد من زوال الخطأ. وجود ملف workflow أو ملفات المصدر لا يعني نجاح البناء. يجب تشغيل workflow يدوياً ومراجعة جميع الخطوات واختبار APK على الجهاز قبل وصف التطبيق بأنه يعمل.

## الترخيص

مصدر Stockfish مرخص تحت GPL-3.0. عند توزيع APK يحتوي على Stockfish أو تعديلات مشتقة منه يجب تضمين الترخيص ومصدر الشفرة المطابق للنسخة الموزعة، بما في ذلك تعديلات المشروع.


## Manual piece labels from the supplied reference images

The file `vision/staunton-reference-labels.json` records the manually identified piece families in the four supplied photographs:
- The isolated set shows the eight back-rank piece types for each color in left-to-right order. Pawns are not visible in that photo.
- The oblique wooden-board photograph is useful for board/perspective study, but overlapping pieces and the camera angle make square-by-square labels unsafe to guess.
- The two close-up photographs show a black knight being held/moved by a hand. They are labeled as transition/occlusion examples, not stable board positions.

The new `PieceLabel` class maps explicit labels to standard FEN piece letters. `BoardPlacementEncoder` accepts exactly 64 labels in a8-to-h1 order and refuses UNKNOWN/OCCLUDED/TRANSITION squares, invalid labels, or positions without exactly one king of each color. It returns only the board-placement field; it does not invent side-to-move, castling, en-passant, or move counters.

**Training status:** These are human-authored class/reference labels, not a trained image model. No pixel-level crops or model weights have been generated from the photographs. Actual visual training requires screenshots from the target games with the board fully visible, labeled board corners, and the correct piece/empty/occluded label for each square. Keep separate training, validation, and test sets. Until a classifier is trained and tested, screenshot analysis must not control taps; only a verified game-provided FEN may be sent to Stockfish.


## Recognition safety gate (pre-classifier)

`BoardRecognitionGate` is a fail-closed boundary for a future image classifier. It requires exactly 64 square labels and 64 confidence values, rejects UNKNOWN/OCCLUDED/TRANSITION labels, rejects invalid or low confidence values (below 0.90), and only returns a board-placement FEN field when the labels pass material checks: one king per color, no more than 16 pieces or 8 pawns per side, no pawns on the first/eighth rank, and no adjacent kings. It does not classify pixels, prove the chess position is legal, or produce the other five FEN fields. It is not connected to automatic tapping. The automatic player continues to require a fresh complete FEN obtained from the game's accessibility text.

The accessibility adapter now clears the cached position whenever the active window tree is unavailable, unreadable, or contains no verified FEN. This reduces the chance of acting on a stale board after leaving a game screen. It does not guarantee every game's accessibility tree exposes FEN.


## Optional on-device piece classifier

The Android app now has an optional LiteRT/Interpreter adapter. It looks for the model at:

`app/src/main/assets/vision/piece-classifier.tflite`

The model contract is fixed: one 96×96 RGB square, float32 values normalized to 0..1, and 13 float32 softmax outputs in the exact order in `vision/train_classifier.py` and `TFLitePieceClassifier.java`. The classifier reads squares in canonical FEN order and maps them to visual cells according to the selected white-at-bottom/black-at-bottom orientation. The runtime checks input/output tensor dimensions and data types before accepting the model. LiteRT dependency is pinned to 2.4.1; Google's Android LiteRT documentation lists that release as current and supports the Interpreter API on Android API 24 and newer, which includes this app's Android 9 minimum. See https://developers.google.com/edge/litert/android.

Each square is cropped from the calibrated quadrilateral using a perspective transform, with a small inset to reduce board-line interference. The app classifies all 64 squares at a low rate on the screen-capture worker thread. `RecognizedBoard` rejects the result unless all 64 labels exceed 0.88 confidence and 0.12 top-two margin, and the placement passes structural checks. The board-corner order is validated to prevent a mirrored coordinate map. The result is then compared with the game's latest accessibility-derived FEN. When a new FEN arrives, the previous visual result is invalidated; automatic moves wait for a fresh visual match whenever a trained classifier is installed.

No `piece-classifier.tflite` model is included in the repository yet, so this integration currently reports that the classifier is not installed. It does not silently treat the handwritten reference labels as a trained model.

## Training pipeline

- `vision/prepare_dataset.py` validates annotated screenshots, corrects perspective to a top-down 8×8 grid, crops each square, rejects uncertain labels, and splits by game/session ID to avoid putting frames from one game into both training and test sets.
- `vision/train_classifier.py` trains a compact 13-class model, evaluates it on the held-out test split, and refuses to export unless the minimum per-class sample counts are met and test accuracy reaches at least 90% and every class has at least 75% recall.
- `vision/requirements-training.txt` pins the training packages.
- `.github/workflows/train-piece-classifier.yml` is a separate manual training workflow. It does not build the Android APK. Its output is an artifact containing the trained model, class order, and metrics. After review, the model must be placed in the Android assets path above before any future APK packaging.

The images supplied so far have been manually catalogued and two standard starting-board layouts have been labeled square-by-square in `vision/staunton-reference-labels.json`. Those labels are references only because the original pixel crops are not present in the repository and there are not enough varied examples per class to train a general recognizer. The hand-held knight images are transition/occlusion examples and must not be treated as stable board frames.

## Current validation state

No Android APK build or model-training run has been started in this development stage. Source files and workflow definitions have been updated, but compilation, unit test execution, model quality, and real-device touch behavior remain unverified. A later readiness review must run the unit tests and inspect CI/build output, then test actual screenshots and touch behavior on the target Android 9 device before creating the APK.


## توصيل إضافي لمسار اللمس والتحقق

- يرسل BoardVision إلى أداة القص إحداثيات المربعات بالترتيب القياسي من a8 إلى h1. أداة BoardFrameAnalyzer وحدها تتولى تحويل الاتجاه حسب موضع الأبيض/الأسود في أسفل الرقعة، حتى لا ينعكس التحويل مرتين.
- حجم القص الآن 96×96، وهو نفس حجم صورة التدريب ومدخل TFLite، ثم تطبق أداة التصنيف نفس ترتيب ألوان RGB والتطبيع إلى 0..1.
- بعد أن يختار Stockfish نقلة، يحسب FenMoveApplier الوضعية المتوقعة كاملة بعد الحركة، بما في ذلك التبييت والأخذ بالتجاوز والترقية وعدادات FEN. لا يسمح المسار باللمس إذا فشل حساب الوضعية.
- بعد اللمس ينتظر التطبيق FEN جديدة من اللعبة، ثم يقارن ترتيب القطع واللون الذي عليه الدور وحقوق التبييت بالوضعية المتوقعة. عند عدم التطابق يتوقف ولا يواصل اللعب.
- مقارنة التحقق تتسامح حاليًا مع اختلاف بعض الألعاب في إظهار مربع الأخذ بالتجاوز أو عدادات النقلات؛ لذلك لا تدّعي مطابقة كل حقول FEN حرفيًا.
- أضيفت اختبارات Java لهذه الحالات، لكنها لم تُشغّل بعد. لا تزال دقة الإحداثيات وسلوك إيماءات اللمس بحاجة إلى اختبار على جهاز Android 9 فعلي.


## فحص حداثة صورة الرقعة

لا نكتفي بوقت انتهاء التعرف على القطع؛ يحتفظ BoardVision أيضًا بوقت وصول إطار الشاشة. إذا تغيرت FEN أثناء تحليل المربعات الـ64، أو كان الإطار قد وصل قبل آخر تحديث للوضعية، تُرفض نتيجة التعرف. هذا يمنع قبول صورة قديمة لمجرد أن تحليلها انتهى بعد وصول FEN جديدة.
