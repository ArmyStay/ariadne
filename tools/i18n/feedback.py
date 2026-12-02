"""Feedback card copy used on the More screen."""

FEEDBACK_KEYS = [
    ("FeedbackCardTitle", "Help make it better"),
    ("FeedbackCardPrompt", "Something confusing, broken, or missing? Write a note you can review before sharing."),
    ("FeedbackSomethingElse", "Something else"),
    ("FeedbackYourNote", "Your note"),
    ("FeedbackPromptHint", "What happened? What would help?"),
    ("FeedbackCopiedReady", "Copied — ready to paste"),
    ("FeedbackCopy", "Copy feedback"),
    ("FeedbackPrivacyNote", "Nothing is sent automatically. No trip names, amounts or photos are attached. Paste your note into a channel you choose."),
    ("FeedbackTopicAccessible", "Feedback topic: {topic}"),
]

CATALOGUES = {
    "en": [value for _, value in FEEDBACK_KEYS],
    "ta": ["இதை இன்னும் சிறப்பாக்க உதவுங்கள்", "குழப்பமா, கோளாறா அல்லது விடுபட்டதா? பகிர்வதற்கு முன் மதிப்பாய்வு செய்யக்கூடிய குறிப்பை எழுதுங்கள்.", "வேறு ஏதாவது", "உங்கள் குறிப்பு", "என்ன நடந்தது? எது உதவும்?", "நகலெடுக்கப்பட்டது — ஒட்டத் தயார்", "கருத்தைப் நகலெடு", "எதுவும் தானாக அனுப்பப்படாது. பயணப் பெயர்கள், தொகைகள் அல்லது படங்கள் இணைக்கப்படாது. நீங்கள் தேர்ந்தெடுக்கும் வழியில் குறிப்பை ஒட்டுங்கள்.", "கருத்து தலைப்பு: {topic}"],
    "hi": ["इसे बेहतर बनाने में मदद करें", "कुछ उलझनभरा, खराब या गायब है? साझा करने से पहले समीक्षा करने के लिए एक नोट लिखें।", "कुछ और", "आपका नोट", "क्या हुआ? किससे मदद मिलेगी?", "कॉपी किया गया — पेस्ट करने के लिए तैयार", "फ़ीडबैक कॉपी करें", "कुछ भी अपने आप नहीं भेजा जाता। यात्रा के नाम, रकम या फ़ोटो संलग्न नहीं होते। अपना नोट चुने हुए माध्यम में पेस्ट करें।", "फ़ीडबैक विषय: {topic}"],
    "fr": ["Aidez-nous à l’améliorer", "Quelque chose prête à confusion, ne fonctionne pas ou manque ? Écrivez une note à relire avant de la partager.", "Autre chose", "Votre note", "Que s’est-il passé ? Qu’est-ce qui aiderait ?", "Copié — prêt à coller", "Copier le retour", "Rien n’est envoyé automatiquement. Aucun nom de voyage, montant ou photo n’est joint. Collez votre note dans le canal de votre choix.", "Sujet du retour : {topic}"],
    "de": ["Hilf mit, die App zu verbessern", "Ist etwas verwirrend, fehlerhaft oder fehlt? Schreibe eine Notiz, die du vor dem Teilen prüfen kannst.", "Etwas anderes", "Deine Notiz", "Was ist passiert? Was würde helfen?", "Kopiert — bereit zum Einfügen", "Feedback kopieren", "Es wird nichts automatisch gesendet. Reisenamen, Beträge oder Fotos werden nicht angehängt. Füge deine Notiz in einem Kanal deiner Wahl ein.", "Feedback-Thema: {topic}"],
    "pl": ["Pomóż nam ulepszyć aplikację", "Coś jest niejasne, nie działa lub czegoś brakuje? Napisz notatkę, którą możesz sprawdzić przed udostępnieniem.", "Coś innego", "Twoja notatka", "Co się stało? Co by pomogło?", "Skopiowano — gotowe do wklejenia", "Kopiuj opinię", "Nic nie jest wysyłane automatycznie. Nazwy podróży, kwoty ani zdjęcia nie są dołączane. Wklej notatkę w wybranym kanale.", "Temat opinii: {topic}"],
    "es": ["Ayúdanos a mejorarlo", "¿Algo resulta confuso, falla o falta? Escribe una nota que puedas revisar antes de compartirla.", "Otra cosa", "Tu nota", "¿Qué ocurrió? ¿Qué ayudaría?", "Copiado — listo para pegar", "Copiar comentarios", "No se envía nada automáticamente. No se adjuntan nombres de viajes, importes ni fotos. Pega tu nota en el canal que elijas.", "Tema del comentario: {topic}"],
    "ko": ["더 나은 앱을 만드는 데 의견을 주세요", "헷갈리거나 작동하지 않거나 빠진 부분이 있나요? 공유 전에 확인할 수 있도록 메모를 남겨 주세요.", "기타", "내 메모", "무슨 일이 있었나요? 어떤 점이 개선되면 좋을까요?", "복사됨 — 붙여넣기 준비 완료", "의견 복사", "아무것도 자동으로 전송되지 않습니다. 여행 이름, 금액, 사진은 첨부되지 않습니다. 원하는 채널에 메모를 붙여 넣으세요.", "의견 주제: {topic}"],
    "ja": ["改善にご協力ください", "分かりにくい点、動作しない箇所、不足している機能はありますか？共有前に確認できるメモを作成できます。", "その他", "メモ", "何が起きましたか？どんな改善が役立ちますか？", "コピーしました — 貼り付けできます", "フィードバックをコピー", "自動送信はされません。旅の名前、金額、写真は添付されません。選んだ方法でメモを貼り付けてください。", "フィードバックの種類：{topic}"],
    "zh-Hans": ["帮助我们改进", "有令人困惑、无法使用或缺少的内容吗？写下备注，可在分享前检查。", "其他", "你的备注", "发生了什么？怎样改进会有帮助？", "已复制，可粘贴", "复制反馈", "内容不会自动发送。不会附带旅程名称、金额或照片。请将备注粘贴到你选择的渠道。", "反馈主题：{topic}"],
    "ar": ["ساعدنا على تحسين التطبيق", "هل هناك شيء مربك أو معطّل أو ناقص؟ اكتب ملاحظة يمكنك مراجعتها قبل مشاركتها.", "شيء آخر", "ملاحظتك", "ماذا حدث؟ ما الذي قد يساعد؟", "تم النسخ — جاهز للصق", "نسخ الملاحظات", "لا يُرسل شيء تلقائيًا. لا تُرفق أسماء الرحلات أو المبالغ أو الصور. الصق ملاحظتك في القناة التي تختارها.", "موضوع الملاحظة: {topic}"],
    "ru": ["Помогите сделать приложение лучше", "Что-то непонятно, не работает или отсутствует? Напишите заметку, которую можно проверить перед отправкой.", "Другое", "Ваша заметка", "Что произошло? Что могло бы помочь?", "Скопировано — можно вставить", "Скопировать отзыв", "Ничего не отправляется автоматически. Названия поездок, суммы и фотографии не прикрепляются. Вставьте заметку в выбранный канал.", "Тема отзыва: {topic}"],
}
