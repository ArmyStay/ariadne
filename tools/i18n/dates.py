"""Compact month and weekday labels plus date order for localized dates."""

DATE_KEYS = [
    ("DateJan", "Jan"), ("DateFeb", "Feb"), ("DateMar", "Mar"), ("DateApr", "Apr"),
    ("DateMay", "May"), ("DateJun", "Jun"), ("DateJul", "Jul"), ("DateAug", "Aug"),
    ("DateSep", "Sep"), ("DateOct", "Oct"), ("DateNov", "Nov"), ("DateDec", "Dec"),
    ("DateLongPattern", "{day} {month} {year}"), ("DateShortPattern", "{day} {month}"),
    ("DateRangePattern", "{start} – {end}"),
    ("DateMon", "Mon"), ("DateTue", "Tue"), ("DateWed", "Wed"), ("DateThu", "Thu"),
    ("DateFri", "Fri"), ("DateSat", "Sat"), ("DateSun", "Sun"),
    ("DateFilingToday", "Filing on: Today, {date}"),
    ("DateFilingOther", "Filing on: {date}"),
]

CATALOGUES = {
    "en": [value for _, value in DATE_KEYS],
    "ta": ["ஜன", "பிப்", "மார்", "ஏப்", "மே", "ஜூன்", "ஜூலை", "ஆக", "செப்", "அக்", "நவ", "டிச", "{day} {month} {year}", "{day} {month}", "{start} – {end}", "திங்", "செவ்", "புத", "வியா", "வெள்", "சனி", "ஞாயி", "பதிவு: இன்று, {date}", "பதிவு: {date}"],
    "hi": ["जन", "फ़र", "मार्च", "अप्रै", "मई", "जून", "जुला", "अग", "सित", "अक्टू", "नव", "दिस", "{day} {month} {year}", "{day} {month}", "{start} – {end}", "सोम", "मंगल", "बुध", "गुरु", "शुक्र", "शनि", "रवि", "दर्ज करें: आज, {date}", "दर्ज करें: {date}"],
    "fr": ["janv.", "févr.", "mars", "avr.", "mai", "juin", "juil.", "août", "sept.", "oct.", "nov.", "déc.", "{day} {month} {year}", "{day} {month}", "du {start} au {end}", "lun.", "mar.", "mer.", "jeu.", "ven.", "sam.", "dim.", "À classer : aujourd’hui, {date}", "À classer : {date}"],
    "de": ["Jan.", "Feb.", "März", "Apr.", "Mai", "Juni", "Juli", "Aug.", "Sep.", "Okt.", "Nov.", "Dez.", "{day}. {month} {year}", "{day}. {month}", "vom {start} bis {end}", "Mo", "Di", "Mi", "Do", "Fr", "Sa", "So", "Zuordnen: heute, {date}", "Zuordnen: {date}"],
    "pl": ["sty", "lut", "mar", "kwi", "maj", "cze", "lip", "sie", "wrz", "paź", "lis", "gru", "{day} {month} {year}", "{day} {month}", "{start} – {end}", "pon.", "wt.", "śr.", "czw.", "pt.", "sob.", "niedz.", "Przypisz: dziś, {date}", "Przypisz: {date}"],
    "es": ["ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic", "{day} de {month} de {year}", "{day} {month}", "del {start} al {end}", "lun", "mar", "mié", "jue", "vie", "sáb", "dom", "Registrar: hoy, {date}", "Registrar: {date}"],
    "ko": ["1월", "2월", "3월", "4월", "5월", "6월", "7월", "8월", "9월", "10월", "11월", "12월", "{year}년 {month} {day}일", "{month} {day}일", "{start} – {end}", "월", "화", "수", "목", "금", "토", "일", "기록 날짜: 오늘, {date}", "기록 날짜: {date}"],
    "ja": ["1月", "2月", "3月", "4月", "5月", "6月", "7月", "8月", "9月", "10月", "11月", "12月", "{year}年{month}{day}日", "{month}{day}日", "{start}～{end}", "月", "火", "水", "木", "金", "土", "日", "記録日：今日、{date}", "記録日：{date}"],
    "zh-Hans": ["1月", "2月", "3月", "4月", "5月", "6月", "7月", "8月", "9月", "10月", "11月", "12月", "{year}年{month}{day}日", "{month}{day}日", "{start}至{end}", "周一", "周二", "周三", "周四", "周五", "周六", "周日", "归档日期：今天，{date}", "归档日期：{date}"],
    "ar": ["يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو", "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر", "{day} {month} {year}", "{day} {month}", "{start} – {end}", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت", "الأحد", "تاريخ الحفظ: اليوم، {date}", "تاريخ الحفظ: {date}"],
    "ru": ["янв.", "февр.", "марта", "апр.", "мая", "июня", "июля", "авг.", "сент.", "окт.", "нояб.", "дек.", "{day} {month} {year} г.", "{day} {month}", "{start} – {end}", "пн", "вт", "ср", "чт", "пт", "сб", "вс", "Дата записи: сегодня, {date}", "Дата записи: {date}"],
}
