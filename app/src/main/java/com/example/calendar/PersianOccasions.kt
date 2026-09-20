package com.example.calendar

enum class OccasionType {
    OFFICIAL_HOLIDAY, // تعطیل رسمی
    NATIONAL,         // ملی و باستانی
    RELIGIOUS,        // مذهبی
    INTERNATIONAL,    // جهانی و بین‌المللی
    HISTORIC          // تاریخی و فرهنگی
}

data class CalendarOccasion(
    val title: String,
    val isHoliday: Boolean = false,
    val type: OccasionType = OccasionType.NATIONAL,
    val description: String = ""
)

data class DayDetails(
    val jalaliDate: JalaliDate,
    val gregorianDateStr: String,
    val hijriDateStr: String,
    val dayOfWeek: String,
    val dayOfYear: Int,
    val daysRemaining: Int,
    val season: String,
    val zodiacSign: String,
    val zodiacSymbol: String,
    val occasions: List<CalendarOccasion>,
    val isOfficialHoliday: Boolean
)

object PersianOccasionsRepository {

    private val OCCASIONS_MAP = mapOf(
        // ==================== فروردین ====================
        "01/01" to listOf(
            CalendarOccasion("جشن نوروز / آغاز سال نو هجری خورشیدی", isHoliday = true, type = OccasionType.OFFICIAL_HOLIDAY),
            CalendarOccasion("روز جهانی شادی و بهار طبیعت", isHoliday = false, type = OccasionType.INTERNATIONAL)
        ),
        "01/02" to listOf(
            CalendarOccasion("عید نوروز (تعطیلات سال نو)", isHoliday = true, type = OccasionType.OFFICIAL_HOLIDAY),
            CalendarOccasion("روز جهانی آب", isHoliday = false, type = OccasionType.INTERNATIONAL)
        ),
        "01/03" to listOf(
            CalendarOccasion("عید نوروز (تعطیلات سال نو)", isHoliday = true, type = OccasionType.OFFICIAL_HOLIDAY),
            CalendarOccasion("روز جهانی هواشناسی", isHoliday = false, type = OccasionType.INTERNATIONAL)
        ),
        "01/04" to listOf(
            CalendarOccasion("عید نوروز (تعطیلات سال نو)", isHoliday = true, type = OccasionType.OFFICIAL_HOLIDAY)
        ),
        "01/06" to listOf(
            CalendarOccasion("روز امید و روز شادباش‌نویسی / زادروز آشور زرتشت", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "01/07" to listOf(
            CalendarOccasion("روز جهانی تئاتر و هنرهای نمایشی", isHoliday = false, type = OccasionType.INTERNATIONAL)
        ),
        "01/12" to listOf(
            CalendarOccasion("روز جمهوری اسلامی ایران", isHoliday = true, type = OccasionType.OFFICIAL_HOLIDAY)
        ),
        "01/13" to listOf(
            CalendarOccasion("روز طبیعت (سیزده‌بدر)", isHoliday = true, type = OccasionType.OFFICIAL_HOLIDAY)
        ),
        "01/18" to listOf(
            CalendarOccasion("روز جهانی بهداشت و سلامتی (WHO)", isHoliday = false, type = OccasionType.INTERNATIONAL)
        ),
        "01/25" to listOf(
            CalendarOccasion("روز بزرگداشت فریدالدین عطار نیشابوری", isHoliday = false, type = OccasionType.HISTORIC)
        ),
        "01/29" to listOf(
            CalendarOccasion("روز ارتش جمهوری اسلامی ایران و نیروی زمینی", isHoliday = false, type = OccasionType.NATIONAL)
        ),

        // ==================== اردیبهشت ====================
        "02/01" to listOf(
            CalendarOccasion("روز بزرگداشت شیخ مصلح‌الدین سعدی شیرازی / روز نثر فارسی", isHoliday = false, type = OccasionType.HISTORIC)
        ),
        "02/02" to listOf(
            CalendarOccasion("جشن اردیبهشتگان (جشن راستی و پاکی در ایران باستان)", isHoliday = false, type = OccasionType.NATIONAL),
            CalendarOccasion("روز زمین پاک (Earth Day)", isHoliday = false, type = OccasionType.INTERNATIONAL)
        ),
        "02/09" to listOf(
            CalendarOccasion("روز ملی شوراها", isHoliday = false, type = OccasionType.NATIONAL),
            CalendarOccasion("روز جهانی روانشناس و مشاور", isHoliday = false, type = OccasionType.INTERNATIONAL)
        ),
        "02/10" to listOf(
            CalendarOccasion("روز ملی خلیج فارس (سالروز اخراج پرتغالی‌ها از تنگه هرمز)", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "02/11" to listOf(
            CalendarOccasion("روز جهانی کار و کارگر (Labour Day)", isHoliday = false, type = OccasionType.INTERNATIONAL)
        ),
        "02/12" to listOf(
            CalendarOccasion("روز معلم و گرامیداشت مقام استاد (شهادت استاد مرتضی مطهری)", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "02/15" to listOf(
            CalendarOccasion("جشن میانه بهار (بهاربد) / روز شیراز", isHoliday = false, type = OccasionType.NATIONAL),
            CalendarOccasion("روز جهانی ماما", isHoliday = false, type = OccasionType.INTERNATIONAL)
        ),
        "02/18" to listOf(
            CalendarOccasion("روز جهانی صلیب سرخ و هلال احمر", isHoliday = false, type = OccasionType.INTERNATIONAL)
        ),
        "02/25" to listOf(
            CalendarOccasion("روز پاسداشت زبان فارسی و بزرگداشت حکیم ابوالقاسم فردوسی", isHoliday = false, type = OccasionType.HISTORIC)
        ),
        "02/28" to listOf(
            CalendarOccasion("روز بزرگداشت حکیم عمر خیام نیشابوری / روز ریاضیات", isHoliday = false, type = OccasionType.HISTORIC),
            CalendarOccasion("روز جهانی موزه و میراث فرهنگی", isHoliday = false, type = OccasionType.INTERNATIONAL)
        ),

        // ==================== خرداد ====================
        "03/01" to listOf(
            CalendarOccasion("روز بزرگداشت صدرالمتالهین ملاصدرا / روز بهره‌وری و بهینه‌سازی مصرف", isHoliday = false, type = OccasionType.HISTORIC)
        ),
        "03/03" to listOf(
            CalendarOccasion("فتح خرمشهر در عملیات بیت‌المقدس / روز مقاومت، ایثار و پیروزی", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "03/06" to listOf(
            CalendarOccasion("جشن خردادگان (جشن تندرستی و رسایی در ایران باستان)", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "03/14" to listOf(
            CalendarOccasion("رحلت حضرت امام خمینی (ره)", isHoliday = true, type = OccasionType.OFFICIAL_HOLIDAY)
        ),
        "03/15" to listOf(
            CalendarOccasion("قیام خونین ۱۵ خرداد", isHoliday = true, type = OccasionType.OFFICIAL_HOLIDAY),
            CalendarOccasion("روز جهانی محیط زیست", isHoliday = false, type = OccasionType.INTERNATIONAL)
        ),
        "03/20" to listOf(
            CalendarOccasion("روز جهانی صنایع دستی", isHoliday = false, type = OccasionType.INTERNATIONAL)
        ),
        "03/24" to listOf(
            CalendarOccasion("روز جهانی اهدای خون", isHoliday = false, type = OccasionType.INTERNATIONAL)
        ),
        "03/25" to listOf(
            CalendarOccasion("روز ملی گل و گیاه", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "03/27" to listOf(
            CalendarOccasion("روز جهانی بیابان‌زدایی و خشکسالی", isHoliday = false, type = OccasionType.INTERNATIONAL)
        ),

        // ==================== تیر ====================
        "04/01" to listOf(
            CalendarOccasion("جشن آب‌پاشونک (آغاز تابستان / طولانی‌ترین روز سال)", isHoliday = false, type = OccasionType.NATIONAL),
            CalendarOccasion("روز ملی اصناف", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "04/06" to listOf(
            CalendarOccasion("روز جهانی مبارزه با مواد مخدر", isHoliday = false, type = OccasionType.INTERNATIONAL)
        ),
        "04/07" to listOf(
            CalendarOccasion("شهادت آیت‌الله دکتر بهشتی و ۷۲ تن از یاران انقلاب / روز قوه قضاییه", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "04/08" to listOf(
            CalendarOccasion("روز مبارزه با سلاح‌های شیمیایی و میکروبی (بمباران شیمیایی سردشت)", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "04/10" to listOf(
            CalendarOccasion("روز صنعت و معدن", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "04/13" to listOf(
            CalendarOccasion("جشن تیرگان (جشن کهن ایرانی آب و پرتاب تیر آرش کمانگیر)", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "04/14" to listOf(
            CalendarOccasion("روز قلم و نویسندگی", isHoliday = false, type = OccasionType.HISTORIC),
            CalendarOccasion("روز شهرداری و دهیاری", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "04/22" to listOf(
            CalendarOccasion("روز ملی فناوری اطلاعات (زادروز محمد بن موسی خوارزمی)", isHoliday = false, type = OccasionType.HISTORIC)
        ),
        "04/25" to listOf(
            CalendarOccasion("روز بهزیستی و تامین اجتماعی", isHoliday = false, type = OccasionType.NATIONAL)
        ),

        // ==================== مرداد ====================
        "05/06" to listOf(
            CalendarOccasion("روز ترویج آموزش‌های فنی و حرفه‌ای و کارآفرینی", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "05/07" to listOf(
            CalendarOccasion("جشن مردادگان (امردادگان - جشن جاودانگی و سرسبزی)", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "05/08" to listOf(
            CalendarOccasion("روز بزرگداشت شیخ شهاب‌الدین سهروردی (شیخ اشراق)", isHoliday = false, type = OccasionType.HISTORIC)
        ),
        "05/09" to listOf(
            CalendarOccasion("روز اهدای خون و تاسیس سازمان انتقال خون", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "05/14" to listOf(
            CalendarOccasion("صدور فرمان مشروطیت در ایران", isHoliday = false, type = OccasionType.HISTORIC)
        ),
        "05/17" to listOf(
            CalendarOccasion("روز خبرنگار (گرامیداشت شهادت محمود صارمی)", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "05/26" to listOf(
            CalendarOccasion("سالروز بازگشت آزادگان سرافراز به میهن اسلامی", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "05/28" to listOf(
            CalendarOccasion("سالروز کودتای ۲۸ مرداد / سالروز فاجعه آتش‌سوزی سینما رکس آبادان", isHoliday = false, type = OccasionType.HISTORIC)
        ),
        "05/30" to listOf(
            CalendarOccasion("روز جهانی مسجد", isHoliday = false, type = OccasionType.RELIGIOUS)
        ),

        // ==================== شهریور ====================
        "06/01" to listOf(
            CalendarOccasion("روز پزشک (زادروز شیخ‌الرئیس ابوعلی سینا)", isHoliday = false, type = OccasionType.HISTORIC)
        ),
        "06/02" to listOf(
            CalendarOccasion("آغاز هفته دولت", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "06/04" to listOf(
            CalendarOccasion("جشن شهریورگان (جشن شایستگی و توانمندی در ایران باستان) / روز کارمند", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "06/05" to listOf(
            CalendarOccasion("روز داروسازی (زادروز محمد بن زکریای رازی)", isHoliday = false, type = OccasionType.HISTORIC)
        ),
        "06/08" to listOf(
            CalendarOccasion("روز مبارزه با تروریسم (شهادت رجایی و باهنر)", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "06/11" to listOf(
            CalendarOccasion("روز ملی صنعت چاپ", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "06/13" to listOf(
            CalendarOccasion("روز بزرگداشت ابوریحان بیرونی / روز تعاون", isHoliday = false, type = OccasionType.HISTORIC)
        ),
        "06/21" to listOf(
            CalendarOccasion("روز ملی سینما", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "06/27" to listOf(
            CalendarOccasion("روز شعر و ادب فارسی / روز بزرگداشت استاد سید محمدحسین شهریار", isHoliday = false, type = OccasionType.HISTORIC)
        ),
        "06/31" to listOf(
            CalendarOccasion("آغاز هفته دفاع مقدس", isHoliday = false, type = OccasionType.NATIONAL)
        ),

        // ==================== مهر ====================
        "07/01" to listOf(
            CalendarOccasion("آغاز سال تحصیلی جدید و بازگشایی مدارس و دانشگاه‌ها", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "07/05" to listOf(
            CalendarOccasion("روز جهانی جهانگردی و گردشگری (World Tourism Day)", isHoliday = false, type = OccasionType.INTERNATIONAL)
        ),
        "07/07" to listOf(
            CalendarOccasion("روز آتش‌نشانی و ایمنی / گرامیداشت فداکاری آتش‌نشانان", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "07/08" to listOf(
            CalendarOccasion("روز بزرگداشت مولوی (جلال‌الدین محمد بلخی)", isHoliday = false, type = OccasionType.HISTORIC),
            CalendarOccasion("روز جهانی ناشنوایان و روز جهانی ترجمه", isHoliday = false, type = OccasionType.INTERNATIONAL)
        ),
        "07/09" to listOf(
            CalendarOccasion("روز جهانی سالمندان", isHoliday = false, type = OccasionType.INTERNATIONAL)
        ),
        "07/10" to listOf(
            CalendarOccasion("جشن مهرگان (جشن کهن ایرانی مهر، دوستی و پیمان)", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "07/13" to listOf(
            CalendarOccasion("روز نیروی انتظامی جمهوری اسلامی ایران", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "07/15" to listOf(
            CalendarOccasion("روز ملی روستا و عشایر", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "07/16" to listOf(
            CalendarOccasion("روز جهانی کودک (Children's Day)", isHoliday = false, type = OccasionType.INTERNATIONAL)
        ),
        "07/20" to listOf(
            CalendarOccasion("روز بزرگداشت لسان‌الغیب خواجه شمس‌الدین حافظ شیرازی", isHoliday = false, type = OccasionType.HISTORIC)
        ),
        "07/26" to listOf(
            CalendarOccasion("روز تربیت بدنی و ورزش", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "07/29" to listOf(
            CalendarOccasion("روز ملی صادرات", isHoliday = false, type = OccasionType.NATIONAL)
        ),

        // ==================== آبان ====================
        "08/01" to listOf(
            CalendarOccasion("روز آمار و برنامه‌ریزی", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "08/07" to listOf(
            CalendarOccasion("سالروز بزرگداشت کوروش بزرگ (روز حقوق بشر ایران باستان)", isHoliday = false, type = OccasionType.HISTORIC)
        ),
        "08/08" to listOf(
            CalendarOccasion("روز نوجوان و بسیج دانش‌آموزی (شهادت حسین فهمیده) / روز پدافند غیرعامل", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "08/10" to listOf(
            CalendarOccasion("جشن آبانگان (جشن کهن ایرانی ستایش آب‌های روان)", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "08/13" to listOf(
            CalendarOccasion("روز دانش‌آموز / روز ملی مبارزه با استکبار جهانی", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "08/14" to listOf(
            CalendarOccasion("روز فرهنگ عمومی", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "08/18" to listOf(
            CalendarOccasion("روز ملی کیفیت", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "08/24" to listOf(
            CalendarOccasion("روز کتاب، کتابخوانی و کتابدار / بزرگداشت علامه سید محمدحسین طباطبایی", isHoliday = false, type = OccasionType.HISTORIC)
        ),

        // ==================== آذر ====================
        "09/05" to listOf(
            CalendarOccasion("روز بسیج مستضعفان و تشکیل ارتش بیست میلیونی", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "09/07" to listOf(
            CalendarOccasion("روز نیروی دریایی ارتش جمهوری اسلامی ایران (حماسه ناوچه پیکان)", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "09/09" to listOf(
            CalendarOccasion("جشن آذرگان (جشن کهن ایرانی آذر و آتش)", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "09/10" to listOf(
            CalendarOccasion("روز مجلس شورای اسلامی (شهادت آیت‌الله سید حسن مدرس)", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "09/12" to listOf(
            CalendarOccasion("روز تصویب قانون اساسی جمهوری اسلامی ایران", isHoliday = false, type = OccasionType.NATIONAL),
            CalendarOccasion("روز جهانی معلولان", isHoliday = false, type = OccasionType.INTERNATIONAL)
        ),
        "09/13" to listOf(
            CalendarOccasion("روز ملی بیمه", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "09/15" to listOf(
            CalendarOccasion("روز حسابدار", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "09/16" to listOf(
            CalendarOccasion("روز دانشجو (گرامیداشت شهدای ۱۶ آذر ۱۳۳۲ دانشگاه تهران)", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "09/25" to listOf(
            CalendarOccasion("روز ملی پژوهش و تحقیق", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "09/26" to listOf(
            CalendarOccasion("روز حمل و نقل و رانندگان", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "09/30" to listOf(
            CalendarOccasion("جشن شب یلدا (چله) / طولانی‌ترین شب سال و پیروزی روشنایی بر تاریکی", isHoliday = false, type = OccasionType.NATIONAL)
        ),

        // ==================== دی ====================
        "10/01" to listOf(
            CalendarOccasion("جشن خرم‌روز (نخستین روز زمستان و انقلاب زمستانی)", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "10/04" to listOf(
            CalendarOccasion("میلاد حضرت عیسی مسیح (ع) / کریسمس (Christmas)", isHoliday = false, type = OccasionType.RELIGIOUS)
        ),
        "10/05" to listOf(
            CalendarOccasion("روز ملی ایمنی در برابر زلزله و بلایای طبیعی (یادبود زلزله بم)", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "10/10" to listOf(
            CalendarOccasion("جشن دیگان (جشن کهن ایرانی آفرینش)", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "10/11" to listOf(
            CalendarOccasion("آغاز سال نو میلادی (New Year's Day)", isHoliday = false, type = OccasionType.INTERNATIONAL)
        ),
        "10/16" to listOf(
            CalendarOccasion("روز شهدای دانشجو (شهادت شهید علم‌الهدی و یاران در هویزه)", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "10/20" to listOf(
            CalendarOccasion("سالروز شهادت میرزا تقی‌خان امیرکبیر در حمام فین کاشان", isHoliday = false, type = OccasionType.HISTORIC)
        ),
        "10/29" to listOf(
            CalendarOccasion("روز ملی هوای پاک", isHoliday = false, type = OccasionType.NATIONAL)
        ),

        // ==================== بهمن ====================
        "11/01" to listOf(
            CalendarOccasion("روز بزرگداشت حکیم ابوالقاسم فردوسی / زادروز فردوسی طوسی", isHoliday = false, type = OccasionType.HISTORIC)
        ),
        "11/02" to listOf(
            CalendarOccasion("جشن بهمنگان (جشن کهن ایرانی اندیشه نیک)", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "11/10" to listOf(
            CalendarOccasion("جشن کهن سده (جشن پیدایش آتش و روشنایی، صدمین روز زمستان)", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "11/12" to listOf(
            CalendarOccasion("بازگشت حضرت امام خمینی (ره) به ایران و آغاز دهه مبارک فجر", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "11/14" to listOf(
            CalendarOccasion("روز ملی فناوری فضایی", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "11/15" to listOf(
            CalendarOccasion("روز جهانی مبارزه با سرطان (World Cancer Day)", isHoliday = false, type = OccasionType.INTERNATIONAL)
        ),
        "11/19" to listOf(
            CalendarOccasion("روز نیروی هوایی ارتش جمهوری اسلامی ایران (بیعت تاریخی همافران)", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "11/22" to listOf(
            CalendarOccasion("سالروز پیروزی شکوهمند انقلاب اسلامی ایران", isHoliday = true, type = OccasionType.OFFICIAL_HOLIDAY)
        ),
        "11/25" to listOf(
            CalendarOccasion("روز بزرگداشت ابوجعفر محمد بن موسی خوارزمی", isHoliday = false, type = OccasionType.HISTORIC)
        ),
        "11/29" to listOf(
            CalendarOccasion("جشن سپندارمذگان (روز عشق، مهرورزی و بزرگداشت بانوان در ایران باستان)", isHoliday = false, type = OccasionType.NATIONAL),
            CalendarOccasion("قیام تاریخی مردم تبریز در ۲۹ بهمن ۱۳۵۶", isHoliday = false, type = OccasionType.NATIONAL)
        ),

        // ==================== اسفند ====================
        "12/05" to listOf(
            CalendarOccasion("روز ملی مهندس / بزرگداشت خواجه نصیرالدین طوسی / جشن اسفندگان", isHoliday = false, type = OccasionType.HISTORIC)
        ),
        "12/07" to listOf(
            CalendarOccasion("سالروز استقلال کانون وکلای دادگستری و روز وکیل مدافع", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "12/14" to listOf(
            CalendarOccasion("روز احسان و نیکوکاری و ترویج فرهنگ انفاق", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "12/15" to listOf(
            CalendarOccasion("روز درختکاری و آغاز هفته منابع طبیعی", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "12/20" to listOf(
            CalendarOccasion("روز ملی راهیان نور", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "12/22" to listOf(
            CalendarOccasion("روز بزرگداشت شهدا و تاسیس بنیاد شهید", isHoliday = false, type = OccasionType.NATIONAL)
        ),
        "12/25" to listOf(
            CalendarOccasion("سالروز پایان سرایش شاهنامه فردوسی بزرگ", isHoliday = false, type = OccasionType.HISTORIC)
        ),
        "12/29" to listOf(
            CalendarOccasion("روز ملی شدن صنعت نفت ایران", isHoliday = true, type = OccasionType.OFFICIAL_HOLIDAY)
        ),
        "12/30" to listOf(
            CalendarOccasion("روز پایان سال و آماده‌باش تحویل سال نو", isHoliday = true, type = OccasionType.OFFICIAL_HOLIDAY)
        )
    )

    fun getOccasionsForDate(month: Int, day: Int): List<CalendarOccasion> {
        val key = "%02d/%02d".format(month, day)
        return OCCASIONS_MAP[key] ?: emptyList()
    }

    fun getAllOccasionsForMonth(month: Int): List<Pair<Int, List<CalendarOccasion>>> {
        val result = mutableListOf<Pair<Int, List<CalendarOccasion>>>()
        for (day in 1..31) {
            val occasions = getOccasionsForDate(month, day)
            if (occasions.isNotEmpty()) {
                result.add(day to occasions)
            }
        }
        return result
    }

    fun getDayDetails(jDate: JalaliDate): DayDetails {
        val (gy, gm, gd) = JalaliCalendar.jalaliToGregorian(jDate.year, jDate.month, jDate.day)
        val gregorianStr = "%04d/%02d/%02d".format(gy, gm, gd)

        // Approximate Hijri conversion for calendar reference
        val hijriYear = (gy - 622) * 33 / 32
        val hijriMonth = ((jDate.month + 6) % 12) + 1
        val hijriDay = ((jDate.day + 14) % 30) + 1
        val hijriStr = "%04d/%02d/%02d".format(hijriYear, hijriMonth, hijriDay)

        // Day of year calculation
        var dayOfYear = 0
        for (m in 1 until jDate.month) {
            dayOfYear += JalaliCalendar.getDaysInJalaliMonth(jDate.year, m)
        }
        dayOfYear += jDate.day

        val totalDaysInYear = if (JalaliCalendar.isLeapJalaliYear(jDate.year)) 366 else 365
        val daysRemaining = totalDaysInYear - dayOfYear

        val season = when (jDate.month) {
            in 1..3 -> "بهار 🌸"
            in 4..6 -> "تابستان ☀️"
            in 7..9 -> "پاییز 🍂"
            else -> "زمستان ❄️"
        }

        val (zodiacSign, zodiacSymbol) = when (jDate.month) {
            1 -> "حمل (فروردین)" to "♈"
            2 -> "ثور (اردیبهشت)" to "♉"
            3 -> "جوزا (خرداد)" to "♊"
            4 -> "سرطان (تیر)" to "♋"
            5 -> "اسد (مرداد)" to "♌"
            6 -> "سنبله (شهریور)" to "♍"
            7 -> "میزان (مهر)" to "♎"
            8 -> "عقرب (آبان)" to "♏"
            9 -> "قوس (آذر)" to "♐"
            10 -> "جدی (دی)" to "♑"
            11 -> "دلو (بهمن)" to "♒"
            else -> "حوت (اسفند)" to "♓"
        }

        val occasions = getOccasionsForDate(jDate.month, jDate.day)
        val isFriday = JalaliCalendar.getDayOfWeekIndex(jDate) == 6
        val isOfficialHoliday = isFriday || occasions.any { it.isHoliday }

        return DayDetails(
            jalaliDate = jDate,
            gregorianDateStr = gregorianStr,
            hijriDateStr = hijriStr,
            dayOfWeek = JalaliCalendar.getDayOfWeekName(jDate),
            dayOfYear = dayOfYear,
            daysRemaining = daysRemaining,
            season = season,
            zodiacSign = zodiacSign,
            zodiacSymbol = zodiacSymbol,
            occasions = occasions,
            isOfficialHoliday = isOfficialHoliday
        )
    }
}
