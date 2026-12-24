package com.haui.ai;

import com.haui.model.Product;
import com.haui.service.ProductService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Internal RAG service for MediFresh AI Pharmacist.
 * Extracts symptom/medicine keywords from customer questions, queries MySQL directly
 * via ProductService/ProductRepository, ranks matching in-stock products, and builds
 * a structured pharmacist consultation with price, uses, dosage, and safety notes.
 */
@ApplicationScoped
public class LocalPharmacyRagService {

    private static final int MAX_RECOMMENDED_PRODUCTS = 3;
    private static final int MAX_SQL_KEYWORDS = 14;
    private static final Pattern DIACRITICS = Pattern.compile("[\\p{InCombiningDiacriticalMarks}\\p{IsM}]+");
    private static final Pattern NON_ALNUM_VI = Pattern.compile("[^\\p{L}\\p{N}\\s]+");

    private static final Set<String> ACCENTED_STOP_WORDS = Set.copyOf(List.of(
            "tôi", "mình", "em", "anh", "chị", "bạn", "cho", "hỏi", "tư", "vấn",
            "thuốc", "sản", "phẩm", "loại", "nào", "gì", "có", "không", "được",
            "nhé", "ạ", "và", "hoặc", "hay", "bị", "đang", "cần", "muốn", "tìm",
            "mua", "giúp", "với", "của", "bên", "nhà", "medifresh", "hiện", "nay",
            "hôm", "qua", "từ", "rất", "hơi", "quá", "hơn", "nhất", "để", "là",
            "thì", "mà", "những", "uống", "dùng", "sử", "dụng", "bôi", "ngậm",
            "giá", "bao", "nhiêu", "tiền", "xin", "chào", "người", "lớn", "trẻ",
            "bé", "nhỏ", "nên", "nếu", "khi", "này", "đó", "cái", "về", "nhẹ",
            "nặng", "vài", "ít", "nhiều", "cảm", "ơn", "vui", "lòng", "trị"
    ));

    private static final Set<String> UNACCENTED_STOP_WORDS = Set.copyOf(List.of(
            "toi", "minh", "em", "anh", "chi", "ban", "cho", "hoi", "tu", "van",
            "thuoc", "san", "pham", "loai", "nao", "gi", "co", "khong", "duoc",
            "nhe", "a", "va", "hoac", "hay", "bi", "dang", "can", "muon", "tim",
            "mua", "giup", "voi", "cua", "ben", "nha", "medifresh", "hien", "nay",
            "hom", "qua", "rat", "hon", "nhat", "de", "la",
            "thi", "ma", "nhung", "uong", "dung", "su", "boi", "ngam", "gia",
            "bao", "nhieu", "tien", "xin", "chao", "nguoi", "lon", "tre", "be",
            "nho", "nen", "neu", "khi", "nay", "do", "cai", "ve", "nang",
            "vai", "it", "on", "vui", "long", "tri"
    ));

    private static final List<String> FILLER_PHRASES = List.of(
            "xin chao", "chao ban", "cam on", "vui long", "tu van giup",
            "cho hoi", "giup minh", "giup toi", "co ban", "co khong",
            "duoc khong", "bao nhieu", "su dung", "cho nguoi lon", "cho tre em",
            "nguoi lon", "tre em"
    );

    private static final Map<String, List<String>> SYMPTOM_EXPANSIONS = createSymptomExpansions();

    @Inject
    ProductService productService;

    public record RagConsultationResult(
            String reply,
            List<Product> products,
            List<String> extractedKeywords
    ) {
    }

    public record ExtractedQuery(
            List<String> displayKeywords,
            List<String> primaryTerms,
            List<String> primaryPhrases,
            List<String> expandedTerms,
            List<String> sqlKeywords,
            boolean inputHasAccents,
            String audienceHint
    ) {
    }

    @Transactional
    public RagConsultationResult consult(String userMessage) {
        String safeMessage = userMessage != null ? userMessage.trim() : "";
        ExtractedQuery query = extractQueryTerms(safeMessage);

        if (query.primaryTerms().isEmpty() && query.expandedTerms().isEmpty()) {
            return new RagConsultationResult(buildGreetingOrClarificationReply(), List.of(), List.of());
        }

        List<Product> candidates = productService.searchAvailableInStockByKeywords(query.sqlKeywords());
        if (candidates.isEmpty()) {
            candidates = productService.getInStockAvailableProductsForCustomer();
        }

        List<Product> matched = rankAndSelectProducts(candidates, query);
        if (matched.isEmpty()) {
            return new RagConsultationResult(
                    buildNoMatchReply(query.displayKeywords()),
                    List.of(),
                    query.displayKeywords()
            );
        }

        String reply = buildConsultationReply(query.displayKeywords(), matched);
        return new RagConsultationResult(reply, matched, query.displayKeywords());
    }

    ExtractedQuery extractQueryTerms(String userMessage) {
        if (userMessage == null || userMessage.isBlank()) {
            return new ExtractedQuery(List.of(), List.of(), List.of(), List.of(), List.of(), false, null);
        }

        String normalizedMsg = Normalizer.normalize(userMessage, Normalizer.Form.NFC);
        String cleanedAccented = NON_ALNUM_VI.matcher(normalizedMsg.toLowerCase(Locale.ROOT)).replaceAll(" ").trim();
        String cleanedNoAccent = removeAccents(cleanedAccented);
        boolean inputHasAccents = !cleanedAccented.equals(cleanedNoAccent);

        String audienceHint = detectAudienceHint(cleanedNoAccent);

        String withoutFillersAccented = stripFillerPhrases(cleanedAccented);
        String withoutFillersNoAccent = stripFillerPhrases(cleanedNoAccent);

        String[] accentedTokens = withoutFillersAccented.isBlank() ? new String[0] : withoutFillersAccented.split("\\s+");
        String[] noAccentTokens = withoutFillersNoAccent.isBlank() ? new String[0] : withoutFillersNoAccent.split("\\s+");

        Set<String> displayKeywords = new LinkedHashSet<>();
        Set<String> primaryTerms = new LinkedHashSet<>();
        List<String> keptAccented = new ArrayList<>();
        List<String> keptNoAccent = new ArrayList<>();

        for (int i = 0; i < accentedTokens.length; i++) {
            String acc = accentedTokens[i].trim();
            String noAcc = (i < noAccentTokens.length) ? noAccentTokens[i].trim() : removeAccents(acc);
            if (acc.length() < 2) {
                continue;
            }
            boolean isStop = inputHasAccents
                    ? isAccentedStopWord(acc, i, accentedTokens)
                    : UNACCENTED_STOP_WORDS.contains(noAcc);
            if (isStop) {
                continue;
            }
            displayKeywords.add(acc);
            primaryTerms.add(acc);
            if (!noAcc.equals(acc)) {
                primaryTerms.add(noAcc);
            }
            keptAccented.add(acc);
            keptNoAccent.add(noAcc);
        }

        Set<String> primaryPhrases = new LinkedHashSet<>();
        for (int i = 0; i + 1 < keptAccented.size(); i++) {
            primaryPhrases.add(keptAccented.get(i) + " " + keptAccented.get(i + 1));
            String noAccPair = keptNoAccent.get(i) + " " + keptNoAccent.get(i + 1);
            primaryPhrases.add(noAccPair);
        }

        Set<String> expandedTerms = new LinkedHashSet<>();
        for (Map.Entry<String, List<String>> entry : SYMPTOM_EXPANSIONS.entrySet()) {
            if (containsWholePhrase(cleanedNoAccent, entry.getKey())
                    || containsWholePhrase(withoutFillersNoAccent, entry.getKey())) {
                for (String expanded : entry.getValue()) {
                    if (!primaryTerms.contains(expanded) && !primaryPhrases.contains(expanded)) {
                        expandedTerms.add(expanded);
                    }
                }
            }
        }

        Set<String> sqlKeywords = new LinkedHashSet<>();
        for (String phrase : primaryPhrases) {
            if (sqlKeywords.size() >= MAX_SQL_KEYWORDS) break;
            sqlKeywords.add(phrase);
        }
        for (String term : primaryTerms) {
            if (sqlKeywords.size() >= MAX_SQL_KEYWORDS) break;
            sqlKeywords.add(term);
        }
        for (String exp : expandedTerms) {
            if (sqlKeywords.size() >= MAX_SQL_KEYWORDS) break;
            sqlKeywords.add(exp);
            String expNoAcc = removeAccents(exp);
            if (!expNoAcc.equals(exp) && sqlKeywords.size() < MAX_SQL_KEYWORDS) {
                sqlKeywords.add(expNoAcc);
            }
        }

        return new ExtractedQuery(
                List.copyOf(displayKeywords),
                List.copyOf(primaryTerms),
                List.copyOf(primaryPhrases),
                List.copyOf(expandedTerms),
                List.copyOf(sqlKeywords),
                inputHasAccents,
                audienceHint
        );
    }

    private boolean isAccentedStopWord(String token, int idx, String[] allTokens) {
        if ("cảm".equals(token)) {
            if (idx + 1 < allTokens.length && "ơn".equals(allTokens[idx + 1])) {
                return true;
            }
            return false;
        }
        if ("ơn".equals(token) && idx > 0 && "cảm".equals(allTokens[idx - 1])) {
            return true;
        }
        return ACCENTED_STOP_WORDS.contains(token);
    }

    private String stripFillerPhrases(String text) {
        String padded = " " + text + " ";
        for (String phrase : FILLER_PHRASES) {
            String phrasePattern = "\\s+" + Pattern.quote(phrase) + "\\s+";
            if (removeAccents(padded).contains(" " + phrase + " ")) {
                padded = removeMatchingPhrase(padded, phrase);
            } else {
                padded = padded.replaceAll(phrasePattern, " ");
            }
        }
        return padded.trim().replaceAll("\\s+", " ");
    }

    private String removeMatchingPhrase(String paddedText, String noAccentPhrase) {
        String[] words = paddedText.trim().split("\\s+");
        String[] target = noAccentPhrase.split("\\s+");
        if (words.length < target.length) {
            return paddedText;
        }
        List<String> result = new ArrayList<>();
        int i = 0;
        while (i < words.length) {
            boolean match = true;
            if (i + target.length <= words.length) {
                for (int j = 0; j < target.length; j++) {
                    if (!removeAccents(words[i + j]).equals(target[j])) {
                        match = false;
                        break;
                    }
                }
            } else {
                match = false;
            }
            if (match) {
                i += target.length;
            } else {
                result.add(words[i]);
                i++;
            }
        }
        return " " + String.join(" ", result) + " ";
    }

    private List<Product> rankAndSelectProducts(List<Product> candidates, ExtractedQuery query) {
        if (candidates == null || candidates.isEmpty()) {
            return List.of();
        }

        List<ScoredProduct> scored = new ArrayList<>();
        for (Product p : candidates) {
            int score = scoreProduct(p, query);
            if (score > 0) {
                scored.add(new ScoredProduct(p, score));
            }
        }

        if (scored.isEmpty()) {
            return List.of();
        }

        scored.sort(Comparator
                .comparingInt(ScoredProduct::score).reversed()
                .thenComparing(
                        sp -> Boolean.TRUE.equals(sp.product().isHot) ? 1 : 0,
                        Comparator.reverseOrder()
                )
                .thenComparing(
                        sp -> sp.product().sold != null ? sp.product().sold : 0,
                        Comparator.reverseOrder()
                )
                .thenComparingInt(sp -> sp.product().id != null ? sp.product().id : Integer.MAX_VALUE));

        int topScore = scored.get(0).score();
        int minScoreThreshold = Math.max(4, (int) Math.ceil(topScore * 0.45));

        List<Product> selected = new ArrayList<>();
        for (ScoredProduct sp : scored) {
            if (selected.size() >= MAX_RECOMMENDED_PRODUCTS) {
                break;
            }
            if (sp.score() >= minScoreThreshold) {
                selected.add(sp.product());
            }
        }
        return selected;
    }

    private int scoreProduct(Product p, ExtractedQuery query) {
        ProductSearchFields fields = ProductSearchFields.from(p);
        int score = 0;

        for (String phrase : query.primaryPhrases()) {
            boolean accentedPhrase = !phrase.equals(removeAccents(phrase));
            if (query.inputHasAccents() && !accentedPhrase) {
                continue;
            }
            score += matchPhraseScore(fields, phrase, query.inputHasAccents(), 30, 20, 12, 8);
        }

        for (String term : query.primaryTerms()) {
            boolean termHasAccents = !term.equals(removeAccents(term));
            if (query.inputHasAccents() && !termHasAccents) {
                // Only use unaccented fallback if the accented counterpart was not present or for ASCII terms
                if (hasAccentedCounterpart(term, query.primaryTerms())) {
                    continue;
                }
            }
            score += matchTermScore(fields, term, query.inputHasAccents(), 12, 8, 6, 4);
        }

        for (String exp : query.expandedTerms()) {
            score += matchTermScore(fields, exp, true, 6, 4, 3, 2);
        }

        if (score > 0 && query.audienceHint() != null) {
            if ("adult".equals(query.audienceHint())) {
                if (containsWholePhrase(fields.allNoAcc(), "nguoi lon")) {
                    score += 3;
                } else if (containsWholePhrase(fields.nameNoAcc(), "tre em")) {
                    score -= 4;
                }
            } else if ("child".equals(query.audienceHint())) {
                if (containsWholePhrase(fields.allNoAcc(), "tre em") || containsWholePhrase(fields.allNoAcc(), "tre nho")) {
                    score += 3;
                } else if (containsWholePhrase(fields.nameNoAcc(), "nguoi lon")) {
                    score -= 4;
                }
            }
        }

        return Math.max(score, 0);
    }

    private boolean hasAccentedCounterpart(String noAccentTerm, List<String> terms) {
        for (String t : terms) {
            if (!t.equals(noAccentTerm) && removeAccents(t).equals(noAccentTerm)) {
                return true;
            }
        }
        return false;
    }

    private int matchPhraseScore(
            ProductSearchFields fields,
            String phrase,
            boolean useAccented,
            int nameW,
            int usesW,
            int catW,
            int detailW
    ) {
        if (useAccented) {
            if (containsWholePhrase(fields.nameAcc(), phrase)) return nameW;
            if (containsWholePhrase(fields.usesAcc(), phrase)) return usesW;
            if (containsWholePhrase(fields.categoryAcc(), phrase)) return catW;
            if (containsWholePhrase(fields.detailAcc(), phrase)) return detailW;
            return 0;
        }
        String pNoAcc = removeAccents(phrase);
        if (containsWholePhrase(fields.nameNoAcc(), pNoAcc)) return nameW;
        if (containsWholePhrase(fields.usesNoAcc(), pNoAcc)) return usesW;
        if (containsWholePhrase(fields.categoryNoAcc(), pNoAcc)) return catW;
        if (containsWholePhrase(fields.detailNoAcc(), pNoAcc)) return detailW;
        return 0;
    }

    private int matchTermScore(
            ProductSearchFields fields,
            String term,
            boolean useAccented,
            int nameW,
            int usesW,
            int catW,
            int detailW
    ) {
        String target = useAccented ? term : removeAccents(term);
        String nameHay = useAccented ? fields.nameAcc() : fields.nameNoAcc();
        String usesHay = useAccented ? fields.usesAcc() : fields.usesNoAcc();
        String catHay = useAccented ? fields.categoryAcc() : fields.categoryNoAcc();
        String detailHay = useAccented ? fields.detailAcc() : fields.detailNoAcc();

        boolean inName = containsWholePhrase(nameHay, target);
        boolean inUses = containsWholePhrase(usesHay, target);
        boolean inCat = containsWholePhrase(catHay, target);
        boolean inDetail = containsWholePhrase(detailHay, target);

        int best = 0;
        if (inName) best = Math.max(best, nameW);
        if (inUses) best = Math.max(best, usesW);
        if (inCat) best = Math.max(best, catW);
        if (inDetail) best = Math.max(best, detailW);

        if (inName && inUses) {
            best += 2;
        }
        return best;
    }

    private String buildConsultationReply(List<String> keywords, List<Product> products) {
        StringBuilder sb = new StringBuilder();
        String kwDisplay = String.join(", ", keywords);
        sb.append("Dựa trên thông tin bạn mô tả");
        if (!kwDisplay.isBlank()) {
            sb.append(" (từ khóa: **").append(kwDisplay).append("**)");
        }
        sb.append(", hệ thống tra cứu dược phẩm nội bộ **MediFresh** gợi ý các sản phẩm phù hợp đang còn hàng:\n\n");

        for (int i = 0; i < products.size(); i++) {
            Product p = products.get(i);
            sb.append(i + 1).append(". **").append(sanitizeInline(p.name)).append("**\n");
            sb.append("   • **Giá bán:** **").append(p.getFormattedPrice()).append("₫ / ").append(p.getDisplayUnit()).append("**");
            if (p.quantity != null && p.quantity > 0) {
                sb.append(" (Còn ").append(p.quantity).append(" ").append(p.getDisplayUnit().toLowerCase(Locale.ROOT)).append(")");
            }
            sb.append(" — [Xem sản phẩm](/product/").append(p.id).append(")\n");
            sb.append("   • **Công dụng:** ").append(resolveUses(p)).append("\n");
            sb.append("   • **Liều dùng:** ").append(resolveDosage(p)).append("\n");
            sb.append("   • **Lưu ý an toàn:** ").append(resolvePrecautions(p)).append("\n");
            if (i < products.size() - 1) {
                sb.append("\n");
            }
        }

        sb.append("\n**Lưu ý chung:** Thông tin tư vấn được tổng hợp từ dữ liệu thuốc tại nhà thuốc MediFresh. Bạn vui lòng đọc kỹ hướng dẫn sử dụng trước khi dùng, không tự ý tăng liều; nếu triệu chứng kéo dài, trở nặng hoặc bạn đang mang thai, cho con bú, có bệnh nền, hãy đến cơ sở y tế hoặc gọi tổng đài **1800 6868** (miễn cước) để được dược sĩ hỗ trợ trực tiếp.");
        return sb.toString();
    }

    private String buildGreetingOrClarificationReply() {
        return "Xin chào! Tôi là **Dược sĩ AI MediFresh** (chế độ tra cứu kho thuốc nội bộ).\n\n"
                + "Bạn vui lòng mô tả rõ **triệu chứng đang gặp** (ví dụ: *đau đầu, sốt nhẹ, ho khan, đau họng, thiếu vitamin*) hoặc **tên thuốc cần tìm** (ví dụ: *Paracetamol, Siro ho, Kudos, Khẩu trang*) để tôi tra cứu trực tiếp trong kho thuốc và tư vấn công dụng, liều dùng cùng lưu ý an toàn cho bạn.";
    }

    private String buildNoMatchReply(List<String> keywords) {
        String kwDisplay = keywords.isEmpty() ? "" : " (**" + String.join(", ", keywords) + "**)";
        return "Hiện tại kho thuốc **MediFresh** chưa tìm thấy sản phẩm còn hàng khớp trực tiếp với nhu cầu" + kwDisplay + ".\n\n"
                + "**Gợi ý chăm sóc an toàn:**\n"
                + "• Bạn có thể thử mô tả cụ thể hơn tên thuốc hoặc triệu chứng (ví dụ: *hạ sốt, giảm đau, ho, vitamin, khẩu trang*).\n"
                + "• Nếu triệu chứng kéo dài, sốt cao, khó thở hoặc có dấu hiệu bất thường, bạn nên đến cơ sở y tế để được bác sĩ thăm khám.\n"
                + "• Hoặc gọi tổng đài dược sĩ **1800 6868** (miễn cước 24/7) để được tư vấn và kiểm tra thuốc thay thế phù hợp.";
    }

    private String resolveUses(Product p) {
        if (p.usesAndEffects != null && !p.usesAndEffects.isBlank()) {
            return truncateClean(sanitizeInline(p.usesAndEffects), 240);
        }
        if (p.shortDesc != null && !p.shortDesc.isBlank()) {
            return truncateClean(sanitizeInline(p.shortDesc), 240);
        }
        if (p.detailDesc != null && !p.detailDesc.isBlank()) {
            return truncateClean(sanitizeInline(p.detailDesc), 240);
        }
        return "Hỗ trợ chăm sóc sức khỏe thuộc nhóm " + p.getCategoryName() + ". Vui lòng xem chi tiết trên bao bì sản phẩm.";
    }

    private String resolveDosage(Product p) {
        if (p.dosageAndUsage != null && !p.dosageAndUsage.isBlank()) {
            return truncateClean(sanitizeInline(p.dosageAndUsage), 240);
        }
        if (p.detailDesc != null && !p.detailDesc.isBlank()) {
            String detailNorm = removeAccents(p.detailDesc.toLowerCase(Locale.ROOT));
            if (detailNorm.contains("lieu") || detailNorm.contains("cach dung")
                    || detailNorm.contains("ngay") || detailNorm.contains("vien")
                    || detailNorm.contains("ml")) {
                return truncateClean(sanitizeInline(p.detailDesc), 240);
            }
        }
        return sanitizeInline(p.getDisplayDosageAndUsage());
    }

    private String resolvePrecautions(Product p) {
        String base = sanitizeInline(p.getDisplayPrecautions());
        if (p.expireDate != null) {
            base = truncateClean(base, 220) + " (HSD: " + p.getFormattedExpireDate() + ")";
        } else {
            base = truncateClean(base, 240);
        }
        return base;
    }

    private static String sanitizeInline(String text) {
        if (text == null) return "";
        return text.replace('*', '•')
                .replaceAll("[\\r\\n]+", "; ")
                .replaceAll("\\s{2,}", " ")
                .trim();
    }

    private static String truncateClean(String text, int maxLen) {
        if (text == null || text.length() <= maxLen) {
            return text != null ? text : "";
        }
        int cut = text.lastIndexOf(' ', maxLen);
        if (cut < maxLen / 2) {
            cut = maxLen;
        }
        return text.substring(0, cut).trim() + "...";
    }

    private static String detectAudienceHint(String cleanedNoAccent) {
        if (containsWholePhrase(cleanedNoAccent, "nguoi lon")) {
            return "adult";
        }
        if (containsWholePhrase(cleanedNoAccent, "tre em")
                || containsWholePhrase(cleanedNoAccent, "tre nho")
                || containsWholePhrase(cleanedNoAccent, "cho be")) {
            return "child";
        }
        return null;
    }

    private static boolean containsWholePhrase(String haystack, String phrase) {
        if (haystack == null || haystack.isBlank() || phrase == null || phrase.isBlank()) {
            return false;
        }
        int fromIndex = 0;
        while ((fromIndex = haystack.indexOf(phrase, fromIndex)) >= 0) {
            boolean leftBoundary = (fromIndex == 0) || !Character.isLetterOrDigit(haystack.charAt(fromIndex - 1));
            int end = fromIndex + phrase.length();
            boolean rightBoundary = (end == haystack.length()) || !Character.isLetterOrDigit(haystack.charAt(end));
            if (leftBoundary && rightBoundary) {
                return true;
            }
            fromIndex++;
        }
        return false;
    }

    static String removeAccents(String s) {
        if (s == null) return "";
        String normalized = Normalizer.normalize(s, Normalizer.Form.NFD);
        return DIACRITICS.matcher(normalized).replaceAll("")
                .replace('đ', 'd')
                .replace('Đ', 'D');
    }

    private static Map<String, List<String>> createSymptomExpansions() {
        Map<String, List<String>> map = new LinkedHashMap<>();
        map.put("dau hong", List.of("ho", "siro", "bổ phế", "đau họng", "cảm"));
        map.put("rat hong", List.of("ho", "siro", "bổ phế", "đau họng"));
        map.put("viem hong", List.of("ho", "siro", "bổ phế", "đau họng"));
        map.put("ho khan", List.of("ho", "siro", "bổ phế"));
        map.put("ho co dom", List.of("ho", "siro", "tiêu đờm", "bổ phế"));
        map.put("ho dom", List.of("ho", "siro", "tiêu đờm", "bổ phế"));
        map.put("ho", List.of("ho", "siro", "bổ phế", "cảm"));

        map.put("ha sot", List.of("hạ sốt", "giảm đau", "paracetamol", "tatanol", "panactol"));
        map.put("sot cao", List.of("hạ sốt", "giảm đau", "paracetamol", "tatanol", "panactol"));
        map.put("sot nhe", List.of("hạ sốt", "giảm đau", "paracetamol", "tatanol", "panactol"));
        map.put("sot", List.of("hạ sốt", "giảm đau", "paracetamol", "tatanol", "panactol"));

        map.put("dau dau", List.of("giảm đau", "hạ sốt", "paracetamol", "tatanol", "panactol", "tk3"));
        map.put("nhuc dau", List.of("giảm đau", "hạ sốt", "paracetamol", "tatanol", "panactol", "tk3"));
        map.put("dau rang", List.of("giảm đau", "paracetamol", "tk3"));
        map.put("giam dau", List.of("giảm đau", "paracetamol", "tatanol", "panactol", "tk3", "voltogel"));

        map.put("dau co", List.of("giảm đau", "voltogel", "cơ", "khớp"));
        map.put("dau khop", List.of("giảm đau", "voltogel", "canxi", "glucosamine", "khớp"));
        map.put("xuong khop", List.of("canxi", "glucosamine", "voltogel", "kudos"));
        map.put("nhuc moi", List.of("giảm đau", "voltogel", "vitamin"));

        map.put("cam cum", List.of("cảm", "cúm", "ho", "hạ sốt", "paracetamol"));
        map.put("cam lanh", List.of("cảm", "ho", "hạ sốt"));
        map.put("so mui", List.of("cảm", "cúm", "nước muối"));
        map.put("nghet mui", List.of("cảm", "cúm", "nước muối"));

        map.put("de khang", List.of("vitamin", "khoáng chất", "kudos", "sủi"));
        map.put("mien dich", List.of("vitamin", "khoáng chất", "kudos"));
        map.put("met moi", List.of("vitamin", "khoáng chất", "kudos", "nmn"));
        map.put("suy nhuoc", List.of("vitamin", "khoáng chất", "kudos", "nmn"));
        map.put("loang xuong", List.of("canxi", "vitamin", "kudos"));
        map.put("lao hoa", List.of("nmn", "vitamin", "chống lão hóa"));

        map.put("da day", List.of("dạ dày", "tiêu hóa", "berberin"));
        map.put("dau bung", List.of("tiêu hóa", "berberin", "dạ dày"));
        map.put("tieu chay", List.of("tiêu hóa", "berberin"));
        map.put("tieu hoa", List.of("tiêu hóa", "berberin", "men vi sinh"));

        map.put("khau trang", List.of("khẩu trang", "bảo hộ", "hamita", "n95"));
        map.put("sat khuan", List.of("bảo hộ", "khẩu trang", "nước muối"));
        map.put("tay trang", List.of("tẩy trang", "cocoon", "da"));
        return map;
    }

    private record ScoredProduct(Product product, int score) {
    }

    private record ProductSearchFields(
            String nameAcc,
            String usesAcc,
            String categoryAcc,
            String detailAcc,
            String nameNoAcc,
            String usesNoAcc,
            String categoryNoAcc,
            String detailNoAcc,
            String allNoAcc
    ) {
        static ProductSearchFields from(Product p) {
            String nameAcc = normalizeText(p.name);
            String usesAcc = normalizeText(joinNonBlank(p.usesAndEffects, p.shortDesc));
            String categoryAcc = normalizeText(p.getCategoryName());
            String detailAcc = normalizeText(joinNonBlank(p.detailDesc, p.dosageAndUsage, p.precautions));

            String nameNoAcc = removeAccents(nameAcc);
            String usesNoAcc = removeAccents(usesAcc);
            String categoryNoAcc = removeAccents(categoryAcc);
            String detailNoAcc = removeAccents(detailAcc);
            String allNoAcc = nameNoAcc + " " + usesNoAcc + " " + categoryNoAcc + " " + detailNoAcc;

            return new ProductSearchFields(
                    nameAcc, usesAcc, categoryAcc, detailAcc,
                    nameNoAcc, usesNoAcc, categoryNoAcc, detailNoAcc, allNoAcc
            );
        }

        private static String normalizeText(String raw) {
            if (raw == null || raw.isBlank()) return "";
            String nfc = Normalizer.normalize(raw, Normalizer.Form.NFC);
            return NON_ALNUM_VI.matcher(nfc.toLowerCase(Locale.ROOT)).replaceAll(" ").trim();
        }

        private static String joinNonBlank(String... parts) {
            StringBuilder sb = new StringBuilder();
            for (String part : parts) {
                if (part != null && !part.isBlank()) {
                    if (!sb.isEmpty()) sb.append(' ');
                    sb.append(part);
                }
            }
            return sb.toString();
        }
    }
}
