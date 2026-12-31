package juloo.keyboard2;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

/**
 * Emoji search in Arabic: type or tap an Arabic word (حب، ضحك، طعام) and the
 * emoji that mean it are listed, ready to be typed.
 *
 * The panel has its own letter row and word chips, because a keyboard cannot
 * type into its own window: the query is built by the panel and only the
 * chosen emoji goes into the app being typed in.
 *
 * The words are in this file, so the search works offline, with no provider
 * and no key.
 */
public final class EmojiSearch
{
  public interface Callback
  {
    /** Type [emoji] into the app being typed in. */
    void insert_emoji(String emoji);
    /** Back to the keyboard. */
    void close_emoji_search();
  }

  /** "emoji|arabic and english words" for every emoji that can be found. */
  private static final String[] DATA = {
    "😀|ضحك ضحكة فرح مبتسم سعيد ابتسامة سن smile happy grin",
    "😃|ضحك فرح مبتسم سعيد smile happy",
    "😄|ضحك فرح مبتسم سعيد smile",
    "😁|ضحك فرح سن مبتسم grin",
    "😆|ضحك هستيري فرح laugh",
    "😂|ضحك دموع فرح هستيري laugh cry",
    "🤣|ضحك قوي فرح هستيري rofl",
    "🙂|ابتسامة هادي مبتسم smile",
    "🙃|مقلوب ابتسامة سخرية upside",
    "😉|غمزة عين wink",
    "😊|ابتسامة خجل سعيد smile blush",
    "😇|ملاك بريء هالة angel",
    "🥰|حب قلوب مبتسم love hearts",
    "😍|عيون قلوب حب معجب love",
    "🤩|نجوم منبهر مبهور star struck",
    "😘|بوسة قلب حب kiss",
    "😋|لذيذ طعام بيشوي yummy",
    "😛|لسان مرح tongue",
    "😜|لسان غمزة مجنون wink tongue",
    "🤪|مجنون لسان crazy",
    "🤑|فلوس غني طمع money",
    "🤗|حضن ترحيب hug",
    "🤭|خجل يد على الفم giggle",
    "🤫|سر سكوت صمت quiet",
    "🤔|تفكير سؤال سرحان think",
    "😐|محايد عادي بلا تعبير neutral",
    "😶|ساكت بلا كلام silent",
    "😏|مكر خبث smirk",
    "😒|زهق مضايق annoyed",
    "🙄|زهق عيون لفوق eye roll",
    "😬|محرج متوتر grimace",
    "😌|مرتاح هادي راحة relief",
    "😔|زعل حزين مهموم sad",
    "😪|نعسان تعبان نوم sleepy",
    "😴|نوم نايم نعسان zzz",
    "😷|مرض كمامة مريض mask",
    "🤒|حرارة مريض مرض sick",
    "🤕|مصاب شدة راس injury",
    "🤢|غثيان مقرف مريض nausea",
    "🤮|ترجيع قرف vomit",
    "🥵|حر حرارة تعبان hot",
    "🥶|برد ساقع تجميد cold",
    "😵|دوخة تعبان dizzy",
    "🤯|عقل منفجر صدمة mind blown",
    "🤠|كوبوي قبعة cowboy",
    "🥳|حفلة احتفال عيد party",
    "😎|نضارة كول ثقة cool",
    "🤓|نيرد دراسه ذكي nerd",
    "😕|مشوش قلق confused",
    "😟|قلق خايف worried",
    "😮|متفاجئ صدمة فم مفتوح wow",
    "😲|متفاجئ صدمة astonished",
    "😳|كسوف محرج خجل blush",
    "🥺|رجا بيتوسل حزين please",
    "😢|دموع حزين بكاء sad tear",
    "😭|بكاء عياط حزين cry",
    "😱|خوف رعب صرخة scream",
    "😡|غضب زعل غاضب angry",
    "😠|غضب مضايق angry",
    "🤬|شتيمة غضب سب angry",
    "😈|شيطان شر mischievous",
    "💀|جمجمة موت خطر skull",
    "👻|شبح خوف ghost",
    "🤖|روبوت ذكاء اصطناعي robot",
    "👍|تمام موافق شاطر لايك like ok",
    "👎|رفض مش موافق dislike",
    "👌|تمام اوكي ok",
    "✌️|سلام نصر فيكتوري victory",
    "🤞|حظ امل fingers crossed",
    "🤟|حب ايد love you",
    "🤘|روك مزيكا rock",
    "👋|سلام باي ترحيب wave",
    "🙏|شكرا دعاء رجا thanks pray",
    "💪|قوة عضلات شدة strong",
    "👏|تصفيق برافو شاطر clap",
    "🙌|تحيا فرح ايدين hooray",
    "❤️|قلب حب احمر love heart",
    "🧡|قلب برتقالي حب orange heart",
    "💛|قلب اصفر حب yellow heart",
    "💚|قلب اخضر حب green heart",
    "💙|قلب ازرق حب blue heart",
    "💜|قلب بنفسجي حب purple heart",
    "🖤|قلب اسود حب black heart",
    "💔|قلب مكسور زعل فراق broken heart",
    "💕|قلوب حب حبين love",
    "💞|قلوب حب revolving",
    "💖|قلب لامع حب sparkle heart",
    "💘|قلب سهم حب cupid",
    "💌|جواب حب رسالة love letter",
    "💋|بوسة شفايف kiss",
    "🌹|وردة حمراء حب rose",
    "💐|بوكيه ورد هدية bouquet",
    "🌷|زهرة توليب وردة tulip",
    "🌻|عباد الشمس زهرة sunflower",
    "🌸|زهرة وردي ساكورا blossom",
    "🌼|زهرة صفراء flower",
    "🌺|زهرة استوائية hibiscus",
    "🍀|حظ برسيم اخضر luck",
    "🌱|نبتة نمو اخضر sprout",
    "🌳|شجرة خضرة tree",
    "🌴|نخلة شاطئ palm",
    "🌵|صبار صحراء cactus",
    "🌙|قمر هلال ليل moon",
    "🌚|قمر وجه ليل moon face",
    "🌞|شمس وجه صباح sun face",
    "⭐|نجمة تقييم نجمة star",
    "🌟|نجمة لامعة بريق glowing star",
    "✨|بريق لمعان سحر sparkles",
    "💫|نجمة دوارة بريق dizzy",
    "⚡|برق كهرباء طاقة lightning",
    "🔥|نار حماس حريق fire",
    "🌈|قوس قزح مطر rainbow",
    "☀️|شمس صباح نور sun",
    "⛅|سحاب شمس جو partly cloudy",
    "☁️|سحاب غيم جو cloud",
    "🌧️|مطر شتا جو rain",
    "⛈️|رعد مطر عاصفة storm",
    "❄️|تلج برد شتا snow",
    "☔|شمسية مطر umbrella",
    "💧|نقطة مياه ماء drop",
    "🌊|بحر موج ماء wave",
    "🌍|ارض عالم كوكب earth كرة ارضية عالم globe",
    "🐶|كلب جرو حيوان dog",
    "🐱|قطة بسة حيوان cat",
    "🐭|فار حيوان mouse",
    "🐰|ارنب حيوان rabbit",
    "🦊|تعلب حيوان fox",
    "🐻|دب حيوان bear",
    "🐼|باندا دب حيوان panda",
    "🦁|اسد حيوان lion",
    "🐮|بقرة حيوان cow",
    "🐷|خنزير حيوان pig",
    "🐸|ضفدع حيوان frog",
    "🐵|قرد حيوان monkey",
    "🐔|فرخة دجاجة حيوان chicken",
    "🐧|بطريق حيوان penguin",
    "🦅|نسر طير حيوان eagle",
    "🦉|بومة طير حكمة owl",
    "🐴|حصان حيوان horse",
    "🦄|يونيكورن حصان خيال unicorn",
    "🐝|نحلة عسل حشرة bee",
    "🦋|فراشة حشرة butterfly",
    "🐢|سلحفاة بطيء turtle",
    "🐍|تعبان حية حيوان snake",
    "🐙|اخطبوط بحر octopus",
    "🐬|دولفين بحر حيوان dolphin",
    "🐳|حوت بحر كبير whale",
    "🦈|قرش بحر خطر shark",
    "🐟|سمكة بحر حيوان fish",
    "🐘|فيل حيوان كبير elephant",
    "🦒|زرافة حيوان giraffe",
    "🐫|جمل صحراء حيوان camel",
    "🐑|خروف حيوان sheep",
    "🦌|غزال حيوان deer",
    "🐕|كلب حيوان dog",
    "🐈|قطة حيوان cat",
    "🕊️|حمامة سلام طير dove",
    "🍎|تفاحة فاكهة حمراء apple",
    "🍌|موز فاكهة banana",
    "🍉|بطيخ فاكهة صيف watermelon",
    "🍇|عنب فاكهة grapes",
    "🍓|فراولة فاكهة strawberry",
    "🍒|كرز فاكهة cherry",
    "🍑|خوخ فاكهة peach",
    "🍍|اناناس فاكهة pineapple",
    "🥭|مانجو فاكهة mango",
    "🥝|كيوي فاكهة kiwi",
    "🍊|برتقال فاكهة orange",
    "🍋|ليمون حامض lemon",
    "🥥|جوز هند فاكهة coconut",
    "🍅|طماطم خضار tomato",
    "🥑|افوكادو خضار avocado",
    "🥦|بروكلي خضار broccoli",
    "🥕|جزر خضار carrot",
    "🌽|درة ذرة خضار corn",
    "🍞|عيش خبز طعام bread",
    "🥐|كرواسون فطور croissant",
    "🧀|جبنة طعام cheese",
    "🥚|بيضة فطور egg",
    "🍳|بيض مقلي فطور fried egg",
    "🥞|بان كيك فطور pancake",
    "🍔|برجر طعام burger",
    "🍟|بطاطس طعام fries",
    "🍕|بيتزا طعام pizza",
    "🌭|هوت دوج ساندوتش hotdog",
    "🥪|ساندوتش طعام sandwich",
    "🌮|تاكو طعام taco",
    "🍝|مكرونة معكرونة pasta",
    "🍜|نودلز شوربة noodles",
    "🍲|شوربة طبيخ soup",
    "🍣|سوشي سمك sushi",
    "🍤|جمبري مقلي shrimp",
    "🍚|رز طعام rice",
    "🍰|تورتة حلويات cake",
    "🎂|تورتة عيد ميلاد birthday cake",
    "🧁|كب كيك حلويات cupcake",
    "🍩|دونات حلويات donut",
    "🍪|بسكوت كوكيز cookie",
    "🍫|شوكولاتة حلويات chocolate",
    "🍬|حلاوة سكر candy",
    "🍭|مصاصة حلويات lollipop",
    "🍿|فشار سينما popcorn",
    "☕|قهوة قهوجي مشروب coffee",
    "🍵|شاي مشروب أخضر tea",
    "🥤|مشروب كوب straw cup",
    "🧃|عصير مشروب juice",
    "🍺|بيرة مشروب beer",
    "🥂|نخب احتفال شرب cheers",
    "🍷|نبيت مشروب wine",
    "🚀|صاروخ فضاء سرعة rocket",
    "✈️|طيارة سفر طيران plane",
    "🚗|عربية سيارة سفر car",
    "🚕|تاكسي عربية taxi",
    "🚌|اتوبيس باص سفر bus",
    "🚑|اسعاف طوارئ ambulance",
    "🚒|مطافي حريق fire truck",
    "🚲|عجلة دراجة bike",
    "🛵|موتوسيكل سكوتر scooter",
    "🚂|قطر سكة حديد train",
    "🚢|سفينة بحر ship",
    "⛵|مركب شراع sailboat",
    "🏠|بيت منزل home",
    "🏢|عمارة شركة building",
    "🏫|مدرسة تعليم school",
    "🏥|مستشفى دكتور hospital",
    "🕌|مسجد جامع islam mosque",
    "⛪|كنيسة church",
    "🗝️|مفتاح سر key",
    "💰|فلوس كيس مال money bag",
    "💵|فلوس ورق دولار cash",
    "💸|فلوس طايرة صرف money wings",
    "💳|كارت بنك فيزا card",
    "💎|الماس جوهرة diamond",
    "⚖️|ميزان عدل قانون justice",
    "🔑|مفتاح فتح key",
    "🔒|قفل مقفول مغلق lock",
    "📱|موبايل تليفون phone",
    "💻|لابتوب كمبيوتر laptop",
    "⌨️|كيبورد لوحة مفاتيح keyboard",
    "🖥️|شاشة كمبيوتر monitor",
    "📷|كاميرا صورة تصوير camera",
    "📚|كتب دراسة علم books",
    "📖|كتاب قراءة study",
    "✏️|قلم رصاص كتابة pencil",
    "✍️|كتابة قلم يد write",
    "📝|مذكرة ملاحظات ورقة note",
    "📅|تقويم تاريخ يوم calendar",
    "📌|دبوس تثبيت pin",
    "📎|مشبك ورق clip",
    "🔗|لينك رابط link",
    "📦|كرتونة شحنة صندوق box",
    "📮|بريد صندوق بريد post",
    "✉️|رسالة ظرف بريد mail",
    "📧|ايميل رسالة بريد email",
    "📞|تليفون مكالمة كول call",
    "📢|اعلان مكبر صوت announce",
    "🔔|جرس تنبيه اشعار bell",
    "🔕|صامت بدون صوت كتم mute",
    "⏰|منبه ساعة وقت alarm",
    "⏳|وقت رمل انتظار hourglass",
    "⌛|وقت خلص انتظار timer",
    "🕐|ساعة وقت ساعة كام time",
    "🏆|كاس جايزة فوز trophy",
    "🥇|ميدالية ذهبية اول gold medal",
    "🥈|ميدالية فضية تاني silver",
    "⚽|كورة قدم كورة soccer",
    "🏀|كورة سلة basket",
    "🎾|تنس كورة tennis",
    "🏓|بينج بونج تنس ping pong",
    "🥊|بوكس ملاكمة boxing",
    "🎮|لعبة فيديو جيم game",
    "🎯|هدف تصويب دقة target",
    "🎲|زهر طاولة نرد dice",
    "🎵|مزيكا نغمة اغنية music",
    "🎶|مزيكا نوتات اغنية notes",
    "🎤|ميكروفون غنا mic",
    "🎧|هيدفون سماعه سماعات headphones",
    "🎸|جيتار مزيكا guitar",
    "🎹|بيانو مزيكا piano",
    "🥁|طبلة درمز drums",
    "🎉|احتفال حفلة فرح party",
    "🎊|احتفال كونفيتي فرح confetti",
    "🎈|بالونة حفلة عيد balloon",
    "🎁|هدية بوكس عيد gift",
    "🎀|فيونكة هدية شريط ribbon",
    "🎄|كريسماس شجرة عيد christmas",
    "🎃|هالوين قرعة pumpkin",
    "🕯️|شمعة نور ذكرى candle",
    "✅|تمام صح موافق check",
    "❌|غلط خطأ ممنوع cross",
    "⭕|صح دايرة circle",
    "❗|تنبيه مهم تعجب exclamation",
    "❓|سؤال استفهام question",
    "💯|مية في المية تمام perfect",
    "♻️|اعادة تدوير recycle",
    "⚠️|تحذير خطر warning",
    "🔴|احمر دايرة red",
    "🟢|اخضر دايرة green",
    "🔵|ازرق دايرة blue",
    "🟡|اصفر دايرة yellow",
    "🟣|بنفسجي دايرة purple",
    "⚪|ابيض دايرة white",
    "⚫|اسود دايرة black",
  };

  private static final String[] LETTERS = {
    "ا", "ب", "ت", "ث", "ج", "ح", "خ",
    "د", "ذ", "ر", "ز", "س", "ش", "ص",
    "ض", "ط", "ظ", "ع", "غ", "ف", "ق",
    "ك", "ل", "م", "ن", "ه", "و", "ي",
  };

  private static final int[] QUICK_WORDS = {
    R.string.in_q_love, R.string.in_q_laugh, R.string.in_q_sad,
    R.string.in_q_food, R.string.in_q_travel, R.string.in_q_animals,
    R.string.in_q_money, R.string.in_q_time, R.string.in_q_greeting,
    R.string.in_q_thanks,
  };

  private static final int MAX_RESULTS = 40;

  private static String[] _emoji;
  private static String[][] _words;

  private final Context _context;
  private final Callback _callback;
  private final LinearLayout _root;
  private final ScrollView _scroll;
  private final TextView _query_view;
  private final LinearLayout _results;
  private final LinearLayout _letters;
  private final LinearLayout _quick;
  private String _query = "";

  public EmojiSearch(Context context, Callback callback)
  {
    _context = context;
    _callback = callback;
    _root = new LinearLayout(context);
    _root.setOrientation(LinearLayout.VERTICAL);
    _scroll = new ScrollView(context);
    _scroll.addView(_root);
    _query_view = new TextView(context);
    _results = new LinearLayout(context);
    _results.setOrientation(LinearLayout.HORIZONTAL);
    _letters = new LinearLayout(context);
    _letters.setOrientation(LinearLayout.VERTICAL);
    _quick = new LinearLayout(context);
    _quick.setOrientation(LinearLayout.HORIZONTAL);
    init_data();
    build();
  }

  public View view()
  {
    return _scroll;
  }

  /* ---- Search -------------------------------------------------------- */

  /** The emoji that match [query], best match first. */
  public static String[] search(String query, int limit)
  {
    init_data();
    String[] tokens = normalize(query).split(" ");
    List<String> found = new ArrayList<String>();
    List<Integer> scores = new ArrayList<Integer>();
    for (int i = 0; i < _emoji.length; i++)
    {
      int score = score(_words[i], tokens);
      if (score <= 0)
        continue;
      int at = 0;
      while (at < scores.size() && scores.get(at) >= score)
        at++;
      scores.add(at, score);
      found.add(at, _emoji[i]);
      if (found.size() > limit * 2)
      {
        found.remove(found.size() - 1);
        scores.remove(scores.size() - 1);
      }
    }
    int size = Math.min(limit, found.size());
    return found.subList(0, size).toArray(new String[size]);
  }

  private static int score(String[] words, String[] tokens)
  {
    int total = 0;
    for (String token : tokens)
    {
      if (token.isEmpty())
        continue;
      int best = 0;
      for (String word : words)
      {
        if (word.equals(token))
          best = Math.max(best, 3);
        else if (word.startsWith(token))
          best = Math.max(best, 2);
        else if (word.contains(token))
          best = Math.max(best, 1);
      }
      if (best == 0)
        return 0;
      total += best;
    }
    return total;
  }

  /** Lower case, no diacritics, unified alef, ya and ta marbuta. */
  static String normalize(String text)
  {
    if (text == null)
      return "";
    StringBuilder builder = new StringBuilder(text.length());
    for (int i = 0; i < text.length(); i++)
    {
      char c = text.charAt(i);
      if (c >= '\u064B' && c <= '\u0652')
        continue;
      if (c == '\u0640')
        continue;
      if (c == 'أ' || c == 'إ' || c == 'آ' || c == 'ٱ')
        c = 'ا';
      else if (c == 'ى')
        c = 'ي';
      else if (c == 'ة')
        c = 'ه';
      else if (c == 'ؤ')
        c = 'و';
      else if (c == 'ئ')
        c = 'ي';
      else if (c == '\u0653' || c == '\u0654' || c == '\u0655')
        continue;
      if (c == '\u200f' || c == '\u200e')
        continue;
      builder.append(Character.toLowerCase(c));
    }
    return builder.toString().trim();
  }

  private static void init_data()
  {
    if (_emoji != null)
      return;
    _emoji = new String[DATA.length];
    _words = new String[DATA.length][];
    for (int i = 0; i < DATA.length; i++)
    {
      int sep = DATA[i].indexOf('|');
      _emoji[i] = DATA[i].substring(0, sep);
      _words[i] = normalize(DATA[i].substring(sep + 1)).split(" ");
    }
  }

  /* ---- The panel ----------------------------------------------------- */

  private void build()
  {
    _root.removeAllViews();
    _root.addView(header());
    _query_view.setTextSize(16);
    _query_view.setPadding(dp(16), dp(2), dp(16), dp(6));
    _query_view.setTextColor(_context.getResources().getColor(R.color.tool_text));
    _root.addView(_query_view);

    HorizontalScrollView results_scroll = new HorizontalScrollView(_context);
    results_scroll.setHorizontalScrollBarEnabled(false);
    results_scroll.addView(_results);
    _root.addView(results_scroll);

    HorizontalScrollView quick_scroll = new HorizontalScrollView(_context);
    quick_scroll.setHorizontalScrollBarEnabled(false);
    quick_scroll.addView(_quick);
    _root.addView(quick_scroll);

    _root.addView(_letters);
    refresh_quick();
    refresh_letters();
    refresh_results();
  }

  private View header()
  {
    LinearLayout header = new LinearLayout(_context);
    header.setOrientation(LinearLayout.HORIZONTAL);
    header.setGravity(Gravity.CENTER_VERTICAL);
    header.setPadding(dp(10), dp(6), dp(10), dp(6));
    TextView title = new TextView(_context);
    title.setText(R.string.in_emoji_search_title);
    title.setTextSize(16);
    title.setTextColor(_context.getResources().getColor(R.color.tool_text));
    title.setLayoutParams(new LinearLayout.LayoutParams(0,
          ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    header.addView(title);
    TextView clear = new TextView(_context);
    clear.setText(R.string.in_clear);
    clear.setTextSize(15);
    clear.setPadding(dp(10), dp(6), dp(10), dp(6));
    clear.setTextColor(_context.getResources().getColor(R.color.tool_text_dim));
    clear.setOnClickListener(new View.OnClickListener()
    {
      public void onClick(View v)
      {
        _query = "";
        refresh_results();
      }
    });
    header.addView(clear);
    TextView back = new TextView(_context);
    back.setText(R.string.in_back);
    back.setTextSize(16);
    back.setPadding(dp(12), dp(6), dp(12), dp(6));
    back.setTextColor(_context.getResources().getColor(R.color.tool_text));
    back.setOnClickListener(new View.OnClickListener()
    {
      public void onClick(View v) { _callback.close_emoji_search(); }
    });
    header.addView(back);
    return header;
  }

  private void refresh_quick()
  {
    _quick.removeAllViews();
    for (int i = 0; i < QUICK_WORDS.length; i++)
    {
      final String word = _context.getString(QUICK_WORDS[i]);
      TextView chip = new TextView(_context);
      chip.setText(word);
      chip.setTextSize(14);
      chip.setGravity(Gravity.CENTER);
      chip.setPadding(dp(12), dp(7), dp(12), dp(7));
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
          ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
      lp.setMargins(dp(4), dp(3), dp(4), dp(3));
      chip.setLayoutParams(lp);
      GradientDrawable bg = new GradientDrawable();
      bg.setCornerRadius(dp(16));
      bg.setColor(_context.getResources().getColor(R.color.tool_cell));
      chip.setBackground(bg);
      chip.setTextColor(_context.getResources().getColor(R.color.tool_text));
      chip.setOnClickListener(new View.OnClickListener()
      {
        public void onClick(View v)
        {
          _query = word;
          refresh_results();
        }
      });
      _quick.addView(chip);
    }
  }

  private void refresh_letters()
  {
    _letters.removeAllViews();
    LinearLayout row = null;
    for (int i = 0; i < LETTERS.length; i++)
    {
      if (i % 7 == 0)
      {
        row = new LinearLayout(_context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        _letters.addView(row);
      }
      row.addView(letter(LETTERS[i]));
    }
    LinearLayout last = new LinearLayout(_context);
    last.setOrientation(LinearLayout.HORIZONTAL);
    last.addView(letter("\u232B"));
    _letters.addView(last);
  }

  private View letter(final String label)
  {
    TextView key = new TextView(_context);
    key.setText(label);
    key.setTextSize(18);
    key.setGravity(Gravity.CENTER);
    key.setPadding(0, dp(9), 0, dp(9));
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
        ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    lp.setMargins(dp(2), dp(2), dp(2), dp(2));
    key.setLayoutParams(lp);
    GradientDrawable bg = new GradientDrawable();
    bg.setCornerRadius(dp(10));
    bg.setColor(_context.getResources().getColor(R.color.tool_cell));
    key.setBackground(bg);
    key.setTextColor(_context.getResources().getColor(R.color.tool_text));
    key.setOnClickListener(new View.OnClickListener()
    {
      public void onClick(View v)
      {
        if (label.length() == 1 && label.charAt(0) == '\u232B')
        {
          if (!_query.isEmpty())
            _query = _query.substring(0, _query.length() - 1);
        }
        else
        {
          _query = _query + label;
        }
        refresh_results();
      }
    });
    return key;
  }

  private void refresh_results()
  {
    String shown = _query.isEmpty()
      ? _context.getString(R.string.in_emoji_search_hint) : _query;
    _query_view.setText(shown);
    _query_view.setTextColor(_context.getResources().getColor(
          _query.isEmpty() ? R.color.tool_text_dim : R.color.tool_text));
    _results.removeAllViews();
    if (_query.isEmpty())
      return;
    for (final String emoji : search(_query, MAX_RESULTS))
    {
      TextView cell = new TextView(_context);
      cell.setText(emoji);
      cell.setTextSize(30);
      cell.setGravity(Gravity.CENTER);
      cell.setPadding(dp(10), dp(4), dp(10), dp(4));
      cell.setOnClickListener(new View.OnClickListener()
      {
        public void onClick(View v) { _callback.insert_emoji(emoji); }
      });
      _results.addView(cell);
    }
  }

  private int dp(int value)
  {
    return (int)(value * _context.getResources().getDisplayMetrics().density);
  }
}
