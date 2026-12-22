package com.example.features.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.PrimaryBlue
import java.text.BreakIterator
import java.util.Locale

data class EmojiEntry(
    val emoji: String,
    val keywords: String
)

private data class EmojiCategory(
    val title: String,
    val emojis: List<EmojiEntry>
)

private fun normalizeEmojiSearch(raw: String): String {
    val tr = raw.trim().lowercase(Locale.forLanguageTag("tr-TR"))
    return buildString(tr.length) {
        for (ch in tr) {
            append(
                when (ch) {
                    'ğ' -> 'g'
                    'ü' -> 'u'
                    'ş' -> 's'
                    'ı' -> 'i'
                    'ö' -> 'o'
                    'ç' -> 'c'
                    else -> ch
                }
            )
        }
    }
}

private val FACE_EMOJIS = listOf(
    EmojiEntry("😀", "mutlu gülümseme sırıtan happy smile grin yüz"),
    EmojiEntry("😃", "mutlu büyük gülüş happy smile neşeli yüz"),
    EmojiEntry("😄", "gülümseme kahkaha neşe happy laugh yüz"),
    EmojiEntry("😁", "sırıtan dişler neşeli grin happy yüz"),
    EmojiEntry("😆", "kahkaha gülme komik haha laugh lol yüz"),
    EmojiEntry("😅", "ter gülümseme rahatlama sweat smile phew yüz"),
    EmojiEntry("😂", "gülme ağlama komik kahkaha lol tears joy yüz"),
    EmojiEntry("🤣", "yerlere yatma kahkaha komik rofl laugh yüz"),
    EmojiEntry("😊", "utangaç tatlı gülümseme blush smile yüz"),
    EmojiEntry("😇", "melek masum hale angel halo yüz"),
    EmojiEntry("🙂", "hafif gülümseme iyi slight smile yüz"),
    EmojiEntry("🙃", "ters yüz şaka ironi upside down yüz"),
    EmojiEntry("😉", "göz kırpma wink flört yüz"),
    EmojiEntry("😌", "huzur rahatlama relieved calm yüz"),
    EmojiEntry("😍", "aşık kalpli gözler love heart eyes yüz"),
    EmojiEntry("🥰", "sevgi dolu kalpler love adore yüz"),
    EmojiEntry("😘", "öpücük öpme kiss love yüz"),
    EmojiEntry("😗", "öpücük ıslık kiss yüz"),
    EmojiEntry("😙", "gülerek öpücük kiss smile yüz"),
    EmojiEntry("😚", "utangaç öpücük kiss blush yüz"),
    EmojiEntry("😋", "lezzetli nefis yum delicious yüz"),
    EmojiEntry("😛", "dil çıkarma şaka tongue playful yüz"),
    EmojiEntry("😝", "komik dil çıkarma tongue wink yüz"),
    EmojiEntry("😜", "çılgın göz kırpma dil zany wink yüz"),
    EmojiEntry("🤪", "çılgın deli komik zany crazy yüz"),
    EmojiEntry("🤨", "şüpheli kaş kaldırma eyebrow skeptical yüz"),
    EmojiEntry("🧐", "inceleme mercek dedektif monocle yüz"),
    EmojiEntry("🤓", "gözlüklü zeki inek nerd smart yüz"),
    EmojiEntry("😎", "havalı güneş gözlüğü cool sunglasses yüz"),
    EmojiEntry("🥸", "kılık değiştirme bıyık gözlük disguise yüz"),
    EmojiEntry("🤩", "hayran yıldızlı gözler star struck wow yüz"),
    EmojiEntry("🥳", "parti kutlama doğum günü party celebrate yüz"),
    EmojiEntry("😏", "imalı sırıtış smirk yüz"),
    EmojiEntry("😒", "bıkkın memnuniyetsiz unamused yüz"),
    EmojiEntry("😞", "üzgün hayal kırıklığı disappointed sad yüz"),
    EmojiEntry("😔", "dalgın üzgün pensive sad yüz"),
    EmojiEntry("😟", "endişeli kaygılı worried yüz"),
    EmojiEntry("😕", "kafası karışık şaşkın confused yüz"),
    EmojiEntry("🙁", "asık surat üzgün frown sad yüz"),
    EmojiEntry("☹️", "çok üzgün somurtkan sad frown yüz"),
    EmojiEntry("😣", "zorlanma sabır persevere yüz"),
    EmojiEntry("😖", "bunalmış şaşkın confounded yüz"),
    EmojiEntry("😫", "yorgun bitkin tired yüz"),
    EmojiEntry("😩", "bıkmış yorgun weary yüz"),
    EmojiEntry("🥺", "yalvaran masum puppy eyes please yüz"),
    EmojiEntry("😢", "ağlayan gözyaşı cry sad yüz"),
    EmojiEntry("😭", "hüngür hüngür ağlama sob cry yüz"),
    EmojiEntry("😤", "sinirli burundan soluma triumph angry yüz"),
    EmojiEntry("😠", "kızgın sinirli angry mad yüz"),
    EmojiEntry("😡", "çok öfkeli kızgın rage angry red yüz"),
    EmojiEntry("🤬", "küfür öfke sansür swearing angry yüz"),
    EmojiEntry("🤯", "kafası patlayan şok mind blown shock yüz"),
    EmojiEntry("😳", "utanmış şaşkın flushed surprised yüz"),
    EmojiEntry("🥵", "sıcak terleme hot heat yüz"),
    EmojiEntry("🥶", "soğuk donma üşüme cold freezing yüz"),
    EmojiEntry("😱", "çığlık korku şok scream shock yüz"),
    EmojiEntry("😨", "korkmuş ürkmüş fearful yüz"),
    EmojiEntry("😰", "terli endişe gergin anxious yüz"),
    EmojiEntry("😥", "üzgün rahatlamış sad sweat yüz"),
    EmojiEntry("😓", "yorgun soğuk ter sweat down yüz"),
    EmojiEntry("🤗", "sarılma kucaklama hug yüz"),
    EmojiEntry("🤔", "düşünen soru merak thinking hmm yüz"),
    EmojiEntry("🤭", "kıkırdama ağzını kapama giggle oops yüz"),
    EmojiEntry("🤫", "sessiz sus gizli shh quiet yüz"),
    EmojiEntry("🤥", "yalancı pinokyo burun lying yüz"),
    EmojiEntry("😶", "sessiz ağızsız speechless yüz"),
    EmojiEntry("😐", "nötr ifadesiz neutral poker yüz"),
    EmojiEntry("😑", "tepkisiz sıkılmış expressionless yüz"),
    EmojiEntry("😬", "gerilmiş sırıtış diş grimace awkward yüz"),
    EmojiEntry("🙄", "göz devirme bıkkın eye roll yüz"),
    EmojiEntry("😯", "şaşırmış sessiz hushed yüz"),
    EmojiEntry("😦", "şaşkın açık ağız frowning open yüz"),
    EmojiEntry("😧", "üzgün şaşkın anguished yüz"),
    EmojiEntry("😮", "şaşırma vay open mouth wow yüz"),
    EmojiEntry("😲", "hayret şok astonished yüz"),
    EmojiEntry("🥱", "esneme uyku sıkılma yawn sleepy yüz"),
    EmojiEntry("😴", "uyuyan uyku zzz sleep yüz"),
    EmojiEntry("🤤", "ağzı sulanan iştah drool yüz"),
    EmojiEntry("😪", "uykulu gözyaşı sleepy yüz"),
    EmojiEntry("😵", "başı dönen sersem dizzy yüz"),
    EmojiEntry("🤐", "fermuar ağız sır sus zipper yüz"),
    EmojiEntry("🥴", "sarhoş sersem woozy yüz"),
    EmojiEntry("🤢", "mide bulantısı hasta sick yeşil yüz"),
    EmojiEntry("🤮", "kusma hasta vomit sick yüz")
)

private val HEART_HAND_EMOJIS = listOf(
    EmojiEntry("❤️", "kırmızı kalp aşk sevgi red heart love"),
    EmojiEntry("🧡", "turuncu kalp sevgi orange heart"),
    EmojiEntry("💛", "sarı kalp dostluk yellow heart"),
    EmojiEntry("💚", "yeşil kalp doğa green heart"),
    EmojiEntry("💙", "mavi kalp imachat blue heart"),
    EmojiEntry("💜", "mor kalp sevgi purple heart"),
    EmojiEntry("🖤", "siyah kalp black heart"),
    EmojiEntry("🤍", "beyaz kalp temiz white heart"),
    EmojiEntry("🤎", "kahverengi kalp brown heart"),
    EmojiEntry("💔", "kırık kalp ayrılık üzgün broken heart"),
    EmojiEntry("❤️‍🔥", "yanan kalp tutku aşk fire heart"),
    EmojiEntry("💕", "iki kalp sevgi two hearts"),
    EmojiEntry("💞", "dönen kalpler sevgi revolving hearts"),
    EmojiEntry("💓", "atan kalp heyecan beating heart"),
    EmojiEntry("💗", "büyüyen kalp sevgi growing heart"),
    EmojiEntry("💖", "parlayan kalp ışıltı sparkling heart"),
    EmojiEntry("💘", "oklu kalp aşk cupid heart"),
    EmojiEntry("💝", "hediye kurdeleli kalp gift heart"),
    EmojiEntry("💟", "kalp süsü heart decoration"),
    EmojiEntry("❣️", "ünlem kalp heart exclamation"),
    EmojiEntry("👍", "beğen tamam iyi el thumbs up ok good"),
    EmojiEntry("👎", "beğenme kötü hayır el thumbs down bad"),
    EmojiEntry("👌", "tamam harika mükemmel ok hand"),
    EmojiEntry("🤌", "italyan parmak el pinched fingers"),
    EmojiEntry("🤏", "azıcık küçük el pinching hand"),
    EmojiEntry("✌️", "zafer barış iki parmak peace victory"),
    EmojiEntry("🤞", "şans dileme parmak çapraz fingers crossed luck"),
    EmojiEntry("🤟", "seni seviyorum el rock love you"),
    EmojiEntry("🤘", "rock metal el sign of horns"),
    EmojiEntry("🤙", "ara beni shaka el call me"),
    EmojiEntry("👈", "sol işaret parmak left point"),
    EmojiEntry("👉", "sağ işaret parmak right point"),
    EmojiEntry("👆", "yukarı işaret parmak up point"),
    EmojiEntry("👇", "aşağı işaret parmak down point"),
    EmojiEntry("☝️", "birinci yukarı parmak index up"),
    EmojiEntry("👋", "el sallama merhaba güle güle wave hi bye"),
    EmojiEntry("🤚", "el kaldırma dur raised back hand"),
    EmojiEntry("🖐️", "beş parmak el hand"),
    EmojiEntry("✋", "dur beşlik el stop high five"),
    EmojiEntry("🖖", "selam vulcan el spock"),
    EmojiEntry("👏", "alkış tebrik clap applause"),
    EmojiEntry("🙌", "kutlama eller yukarı hurra hooray"),
    EmojiEntry("👐", "açık eller sarılma open hands"),
    EmojiEntry("🤲", "dua avuçlar palms up"),
    EmojiEntry("🤝", "el sıkışma anlaşma dostluk handshake"),
    EmojiEntry("🙏", "dua teşekkür lütfen rica pray thanks please"),
    EmojiEntry("💪", "güç kas kuvvetli strong muscle"),
    EmojiEntry("🫶", "el kalp sevgi heart hands")
)

private val CELEBRATION_NATURE_EMOJIS = listOf(
    EmojiEntry("🔥", "ateş alev bomba süper fire lit hot"),
    EmojiEntry("✨", "parıltı yıldız ışıltı sparkles magic"),
    EmojiEntry("⭐", "yıldız favori star"),
    EmojiEntry("🌟", "parlayan yıldız harika glowing star"),
    EmojiEntry("💫", "kayan yıldız baş dönmesi dizzy star"),
    EmojiEntry("💥", "patlama bomba boom crash"),
    EmojiEntry("💯", "yüzde yüz tam puan 100"),
    EmojiEntry("🎉", "kutlama parti konfeti party popper"),
    EmojiEntry("🎊", "konfeti topu kutlama confetti"),
    EmojiEntry("🎈", "balon parti doğum günü balloon"),
    EmojiEntry("🎁", "hediye paket sürpriz gift present"),
    EmojiEntry("🏆", "kupa şampiyon ödül trophy winner"),
    EmojiEntry("🥇", "birinci altın madalya first gold medal"),
    EmojiEntry("⚽", "futbol top spor maç soccer football"),
    EmojiEntry("🏀", "basketbol top spor basketball"),
    EmojiEntry("🎮", "oyun konsol kol video game"),
    EmojiEntry("🎵", "müzik nota şarkı music note"),
    EmojiEntry("🎶", "müzik notalar şarkı notes music"),
    EmojiEntry("🎤", "mikrofon şarkı söyleme mic sing"),
    EmojiEntry("🎧", "kulaklık müzik dinleme headphones"),
    EmojiEntry("📷", "kamera fotoğraf çekim camera photo"),
    EmojiEntry("☕", "kahve çay sıcak içecek coffee tea"),
    EmojiEntry("🍕", "pizza yemek dilim food"),
    EmojiEntry("🍔", "hamburger burger yemek food"),
    EmojiEntry("🍟", "patates kızartması fries food"),
    EmojiEntry("🍰", "pasta kek tatlı doğum günü cake"),
    EmojiEntry("🍓", "çilek meyve strawberry"),
    EmojiEntry("🌹", "gül çiçek aşk kırmızı rose flower"),
    EmojiEntry("🌸", "kiraz çiçeği pembe flower blossom"),
    EmojiEntry("🌻", "ayçiçeği çiçek güneş sunflower"),
    EmojiEntry("🌈", "gökkuşağı renkli rainbow"),
    EmojiEntry("☀️", "güneş sıcak yaz sun"),
    EmojiEntry("🌙", "ay hilal gece iyi geceler moon night"),
    EmojiEntry("⚡", "şimşek yıldırım hız enerji lightning"),
    EmojiEntry("❄️", "kar tanesi kış soğuk snow winter"),
    EmojiEntry("🌊", "dalga deniz okyanus su wave sea"),
    EmojiEntry("🦋", "kelebek doğa mavi butterfly"),
    EmojiEntry("🐱", "kedi sevimli hayvan cat"),
    EmojiEntry("🐶", "köpek sevimli hayvan dog"),
    EmojiEntry("🦉", "baykuş imachat kuş owl")
)

private val FLAG_EMOJIS = listOf(
    EmojiEntry("🇹🇷", "türkiye tr bayrak turkey flag"),
    EmojiEntry("🇦🇿", "azerbaycan az bayrak azerbaijan flag"),
    EmojiEntry("🇰🇿", "kazakistan kz bayrak kazakhstan flag"),
    EmojiEntry("🇺🇿", "özbekistan uz bayrak uzbekistan flag"),
    EmojiEntry("🇹🇲", "türkmenistan tm bayrak turkmenistan flag"),
    EmojiEntry("🇰🇬", "kırgızistan kg bayrak kyrgyzstan flag"),
    EmojiEntry("🇩🇪", "almanya de bayrak germany flag"),
    EmojiEntry("🇺🇸", "amerika abd us bayrak usa america flag"),
    EmojiEntry("🇬🇧", "ingiltere birleşik krallık gb uk bayrak britain flag"),
    EmojiEntry("🇫🇷", "fransa fr bayrak france flag"),
    EmojiEntry("🇮🇹", "italya it bayrak italy flag"),
    EmojiEntry("🇪🇸", "ispanya es bayrak spain flag"),
    EmojiEntry("🇵🇹", "portekiz pt bayrak portugal flag"),
    EmojiEntry("🇳🇱", "hollanda nl bayrak netherlands flag"),
    EmojiEntry("🇧🇪", "belçika be bayrak belgium flag"),
    EmojiEntry("🇨🇭", "isviçre ch bayrak switzerland flag"),
    EmojiEntry("🇦🇹", "avusturya at bayrak austria flag"),
    EmojiEntry("🇸🇪", "isveç se bayrak sweden flag"),
    EmojiEntry("🇳🇴", "norveç no bayrak norway flag"),
    EmojiEntry("🇩🇰", "danimarka dk bayrak denmark flag"),
    EmojiEntry("🇫🇮", "finlandiya fi bayrak finland flag"),
    EmojiEntry("🇵🇱", "polonya pl bayrak poland flag"),
    EmojiEntry("🇬🇷", "yunanistan gr bayrak greece flag"),
    EmojiEntry("🇺🇦", "ukrayna ua bayrak ukraine flag"),
    EmojiEntry("🇷🇺", "rusya ru bayrak russia flag"),
    EmojiEntry("🇯🇵", "japonya jp bayrak japan flag"),
    EmojiEntry("🇰🇷", "güney kore kr bayrak korea flag"),
    EmojiEntry("🇨🇳", "çin cn bayrak china flag"),
    EmojiEntry("🇮🇳", "hindistan in bayrak india flag"),
    EmojiEntry("🇵🇰", "pakistan pk bayrak pakistan flag"),
    EmojiEntry("🇸🇦", "suudi arabistan sa bayrak saudi arabia flag"),
    EmojiEntry("🇦🇪", "birleşik arap emirlikleri dubai ae bayrak uae flag"),
    EmojiEntry("🇶🇦", "katar qa bayrak qatar flag"),
    EmojiEntry("🇪🇬", "mısır eg bayrak egypt flag"),
    EmojiEntry("🇲🇦", "fas ma bayrak morocco flag"),
    EmojiEntry("🇧🇷", "brezilya br bayrak brazil flag"),
    EmojiEntry("🇦🇷", "arjantin ar bayrak argentina flag"),
    EmojiEntry("🇲🇽", "meksika mx bayrak mexico flag"),
    EmojiEntry("🇨🇦", "kanada ca bayrak canada flag"),
    EmojiEntry("🇦🇺", "avustralya au bayrak australia flag"),
    EmojiEntry("🇿🇦", "güney afrika za bayrak south africa flag"),
    EmojiEntry("🇳🇿", "yeni zelanda nz bayrak new zealand flag"),
    EmojiEntry("🇮🇪", "irlanda ie bayrak ireland flag"),
    EmojiEntry("🇨🇿", "çekya çek cumhuriyeti cz bayrak czechia flag"),
    EmojiEntry("🇭🇺", "macaristan hu bayrak hungary flag"),
    EmojiEntry("🇷🇴", "romanya ro bayrak romania flag"),
    EmojiEntry("🇧🇬", "bulgaristan bg bayrak bulgaria flag"),
    EmojiEntry("🇯🇴", "ürdün jo bayrak jordan flag")
)

private val ALL_EMOJIS: List<EmojiEntry> =
    FACE_EMOJIS + HEART_HAND_EMOJIS + CELEBRATION_NATURE_EMOJIS + FLAG_EMOJIS

private val EMOJI_CATEGORIES = listOf(
    EmojiCategory(title = "Tümü (${ALL_EMOJIS.size})", emojis = ALL_EMOJIS),
    EmojiCategory("Yüzler", FACE_EMOJIS),
    EmojiCategory("Kalp & El", HEART_HAND_EMOJIS),
    EmojiCategory("Kutlama", CELEBRATION_NATURE_EMOJIS),
    EmojiCategory("Bayraklar", FLAG_EMOJIS)
)

internal fun deleteLastGrapheme(text: String): String {
    if (text.isEmpty()) return text
    val iterator = BreakIterator.getCharacterInstance()
    iterator.setText(text)
    val end = iterator.last()
    val prev = iterator.previous()
    return if (prev != BreakIterator.DONE && prev >= 0 && prev < end) {
        text.substring(0, prev)
    } else {
        text.dropLast(1)
    }
}

@Composable
fun ChatEmojiPanel(
    onEmojiSelected: (String) -> Unit,
    onBackspace: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .height(332.dp)
            .testTag("chat_emoji_panel")
    ) {
        SearchableEmojiPickerContent(
            onEmojiSelected = onEmojiSelected,
            showChatControls = true,
            onBackspace = onBackspace,
            onClose = onClose,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
fun SearchableEmojiPickerContent(
    onEmojiSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    showChatControls: Boolean = false,
    onBackspace: () -> Unit = {},
    onClose: () -> Unit = {}
) {
    val focusManager = LocalFocusManager.current
    var selectedCategoryIndex by rememberSaveable { mutableIntStateOf(0) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    val activeCategory = remember(selectedCategoryIndex) {
        EMOJI_CATEGORIES.getOrElse(selectedCategoryIndex) { EMOJI_CATEGORIES.first() }
    }

    val displayedEmojis = remember(searchQuery, activeCategory) {
        val trimmed = searchQuery.trim()
        if (trimmed.isEmpty()) {
            activeCategory.emojis
        } else {
            val normalizedQuery = normalizeEmojiSearch(trimmed)
            ALL_EMOJIS.filter { entry ->
                entry.emoji.contains(trimmed) ||
                    normalizeEmojiSearch(entry.keywords).contains(normalizedQuery)
            }
        }
    }

    Column(modifier = modifier) {
        // Search Bar + optional Backspace / Close controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Emoji veya bayrak ara (örn: kalp, Türkiye)...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(PrimaryBlue),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("chat_emoji_search_input")
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { searchQuery = "" },
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("chat_emoji_search_clear")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Aramayı temizle",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            if (showChatControls) {
                Spacer(modifier = Modifier.width(2.dp))
                IconButton(
                    onClick = onBackspace,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("chat_emoji_backspace")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Backspace,
                        contentDescription = "Sil",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("chat_emoji_close")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Emoji panelini kapat",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Category Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EMOJI_CATEGORIES.forEachIndexed { index, category ->
                val selected = searchQuery.isBlank() && selectedCategoryIndex == index
                FilterChip(
                    selected = selected,
                    onClick = {
                        searchQuery = ""
                        selectedCategoryIndex = index
                    },
                    label = {
                        Text(
                            text = category.title,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PrimaryBlue.copy(alpha = 0.16f),
                        selectedLabelColor = PrimaryBlue
                    ),
                    modifier = Modifier.testTag("chat_emoji_tab_$index")
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

        if (displayedEmojis.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "\"${searchQuery.trim()}\" için emoji bulunamadı.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 48.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                items(displayedEmojis, key = { it.emoji }) { entry ->
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.45f))
                            .clickable { onEmojiSelected(entry.emoji) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = entry.emoji,
                            fontSize = 24.sp
                        )
                    }
                }
            }
        }
    }
}
