package app.kohi;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Your coffee profile, worked out on the phone from your own coffees, brews and ratings: where
 * your coffee grows, its flavours, process, roast and variety, how you brew, a one-line summary
 * and what to try next. Each part says what you drink (how often) and what you like (your
 * ratings). Opens once you have had {@link #NEEDED} different coffees; more bags of the same
 * coffee count once.
 */
public final class Profile {

    public static final int NEEDED = 5;

    /** A share or average to show as a bar: label, how many coffees, and their average score. */
    public static final class Part {
        public final String label;
        public final int count;          // coffees (or brews, where said)
        public final double score;       // average score of the rated ones, 0 if none rated
        public final int rated;          // how many of them had a score
        public final List<String> detail = new ArrayList<>();   // e.g. the subfamilies of a flavour family

        Part(String label, int count, double score, int rated) {
            this.label = label;
            this.count = count;
            this.score = score;
            this.rated = rated;
        }
    }

    /** One heading's worth: the parts by how often, the best-liked one, and plain sentences. */
    public static final class Section {
        public final String title;
        public final List<Part> parts = new ArrayList<>();
        public final List<String> lines = new ArrayList<>();
        public int total;                // what the shares are out of

        Section(String title) {
            this.title = title;
        }
    }

    // ---- the result ----------------------------------------------------------------------------

    public int coffees;                  // different coffees
    public int rated;                    // of those, how many have a score
    public String type = "";             // a short name for your taste, e.g. "Bright & fruity"
    public String summary = "";          // one sentence
    public final List<Section> sections = new ArrayList<>();
    public final List<String> tryNext = new ArrayList<>();

    public boolean ready() {
        return coffees >= NEEDED;
    }

    // ---- one coffee (bags of it joined) --------------------------------------------------------

    static final class Coffee {
        String name = "", roaster = "", country = "", region = "", process = "", roast = "", method = "";
        double altitude;                 // middle of its range in m, 0 if unknown
        final Set<String> varieties = new LinkedHashSet<>();
        final Set<String> families = new LinkedHashSet<>();
        final Set<String> flavours = new LinkedHashSet<>();     // subfamilies, e.g. "citrus"
        double score;                    // average rating of its rated brews (else its own rating), 0 = none
    }

    static String key(Bean b) {
        return (b.name + "|" + b.roaster).toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\d|]+", "");
    }

    static List<Coffee> coffees(List<Bean> beans) {
        Map<String, List<Bean>> groups = new LinkedHashMap<>();
        for (Bean b : beans) {
            if (b.name.trim().isEmpty()) continue;
            groups.computeIfAbsent(key(b), k -> new ArrayList<>()).add(b);
        }
        List<Coffee> out = new ArrayList<>();
        for (List<Bean> bags : groups.values()) {
            Coffee c = new Coffee();
            int ratedBrews = 0;
            double sum = 0;
            int ownRatings = 0;
            double ownSum = 0;
            Map<String, Integer> methods = new HashMap<>();
            for (Bean b : bags) {
                if (c.name.isEmpty()) c.name = b.name.trim();
                if (c.roaster.isEmpty()) c.roaster = b.roaster.trim();
                if (c.country.isEmpty()) c.country = country(b.origin);
                if (c.region.isEmpty()) c.region = b.region.trim();
                if (c.process.isEmpty()) c.process = process(b.process);
                if (c.roast.isEmpty()) c.roast = b.roast.trim();
                if (c.altitude == 0) c.altitude = altitude(b.altitude);
                c.varieties.addAll(varieties(b.variety));
                flavours(b.notes, c.families, c.flavours);
                for (Brew r : b.brews) {
                    if (r.rating > 0) { ratedBrews++; sum += r.rating; }
                    if (!r.method.isEmpty()) methods.merge(r.method, 1, Integer::sum);
                }
                if (b.rating > 0) { ownRatings++; ownSum += b.rating; }
                if (!b.method.isEmpty()) methods.merge(b.method, 0, Integer::sum);
            }
            c.score = ratedBrews > 0 ? sum / ratedBrews : ownRatings > 0 ? ownSum / ownRatings : 0;
            c.method = top(methods);
            out.add(c);
        }
        return out;
    }

    private static String top(Map<String, Integer> counts) {
        String best = "";
        int n = -1;
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            if (e.getValue() > n) { n = e.getValue(); best = e.getKey(); }
        }
        return best;
    }

    // ---- reading the bean's words --------------------------------------------------------------

    static String country(String origin) {
        String c = PageReader.countryIn(origin == null ? "" : origin);
        if (!c.isEmpty()) return c;
        String t = origin == null ? "" : origin.trim();
        int comma = t.indexOf(',');
        return comma > 0 ? t.substring(0, comma).trim() : t;
    }

    static String process(String p) {
        String found = PageReader.processIn(p == null ? "" : p);
        return !found.isEmpty() ? found : p == null ? "" : PageReader.cap(p.trim().toLowerCase(Locale.ROOT));
    }

    static List<String> varieties(String v) {
        List<String> out = new ArrayList<>();
        if (v == null) return out;
        for (String part : v.split("\\s*(?:,|/|&|\\+|;|\\band\\b|\\ben\\b)\\s*")) {
            String t = part.replaceAll("\\(.*?\\)", "").trim();
            if (t.length() < 2 || t.matches("\\d+")) continue;
            if (t.equalsIgnoreCase("geisha")) t = "Gesha";
            out.add(PageReader.cap(t));
        }
        return out;
    }

    private static final Pattern NUM = Pattern.compile("(\\d{1,2}[.,]\\d{3}|\\d{3,4})");

    /** "1600–1900 m" → 1750, "1.800 masl" → 1800, nothing usable → 0. */
    static double altitude(String a) {
        if (a == null) return 0;
        Matcher m = NUM.matcher(a);
        double sum = 0;
        int n = 0;
        while (m.find() && n < 2) {
            int v = Integer.parseInt(m.group(1).replaceAll("[.,]", ""));
            if (v >= 300 && v <= 3500) { sum += v; n++; }
        }
        return n == 0 ? 0 : sum / n;
    }

    // Flavour families and their words (English, Dutch, some German), from the roasters' notes.
    // Each row: family, subfamily, then the words. The longest matching word wins.
    private static final String[][] FLAVOURS = {
            {"Fruity", "citrus", "citrus", "lemon", "lime", "orange", "grapefruit", "bergamot", "mandarin", "tangerine", "yuzu", "clementine", "citroen", "limoen", "sinaasappel", "mandarijn", "grapefruit", "zitrone", "orange peel"},
            {"Fruity", "berry", "berry", "berries", "blueberry", "strawberry", "raspberry", "blackberry", "blackcurrant", "redcurrant", "cranberry", "cassis", "bes", "bessen", "aardbei", "framboos", "bosbes", "blauwe bes", "braam", "zwarte bes", "rode bes", "beere", "erdbeere", "himbeere"},
            {"Fruity", "stone fruit", "stone fruit", "peach", "apricot", "cherry", "plum", "nectarine", "perzik", "abrikoos", "kers", "kersen", "pruim", "pfirsich", "kirsche", "aprikose"},
            {"Fruity", "tropical", "tropical", "mango", "pineapple", "passion fruit", "passionfruit", "papaya", "lychee", "guava", "banana", "kiwi", "tropisch", "ananas", "passievrucht", "lychee", "banaan"},
            {"Fruity", "apple & pear", "apple", "green apple", "red apple", "pear", "appel", "groene appel", "peer", "apfel", "birne"},
            {"Fruity", "grape & dried fruit", "grape", "raisin", "date", "fig", "prune", "dried fruit", "druif", "rozijn", "rozijnen", "vijg", "dadel", "gedroogd fruit"},
            {"Floral", "floral", "floral", "flower", "jasmine", "rose", "hibiscus", "lavender", "elderflower", "chamomile", "orange blossom", "honeysuckle", "bloemig", "bloemen", "jasmijn", "roos", "vlierbloesem", "kamille", "blumig", "jasmin"},
            {"Sweet", "chocolate", "chocolate", "dark chocolate", "milk chocolate", "cocoa", "cacao", "chocolade", "pure chocolade", "melkchocolade", "schokolade", "kakao"},
            {"Sweet", "caramel & sugar", "caramel", "toffee", "butterscotch", "brown sugar", "molasses", "panela", "syrup", "maple", "sugar cane", "cola", "karamel", "bruine suiker", "stroop", "rietsuiker", "karamell"},
            {"Sweet", "honey & vanilla", "honey", "vanilla", "honing", "vanille", "honig"},
            {"Nutty", "nutty", "nut", "nuts", "nutty", "almond", "hazelnut", "walnut", "peanut", "pecan", "macadamia", "marzipan", "praline", "noot", "noten", "nootachtig", "amandel", "hazelnoot", "walnoot", "pinda", "nuss", "mandel", "haselnuss"},
            {"Spicy", "spicy", "spice", "spicy", "cinnamon", "clove", "cardamom", "nutmeg", "pepper", "ginger", "anise", "liquorice", "licorice", "kaneel", "kruidnagel", "kardemom", "nootmuskaat", "peper", "gember", "kruidig", "drop", "zimt", "gewürz"},
            {"Winey & fermented", "winey", "wine", "winey", "red wine", "port", "rum", "whisky", "brandy", "liqueur", "boozy", "fermented", "funky", "wijn", "rode wijn", "likeur", "wein"},
            {"Tea-like & herbal", "tea & herbal", "tea", "black tea", "earl grey", "green tea", "herbal", "mint", "lemongrass", "thee", "zwarte thee", "kruiden", "munt", "tee"},
            {"Roasty & earthy", "roasty & earthy", "tobacco", "cedar", "earthy", "smoky", "toast", "toasted", "malt", "roasted", "woody", "leather", "tabak", "aards", "rokerig", "geroosterd", "mout", "erdig"},
    };

    /** Adds the families and subfamilies the notes mention. */
    static void flavours(String notes, Set<String> families, Set<String> subs) {
        if (notes == null || notes.trim().isEmpty()) return;
        String text = " " + notes.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\s]+", " ") + " ";
        text = text.replaceAll("\\s+", " ");
        // Longest words first, so "green apple" is read before "apple", and "orange blossom" before "orange".
        List<String[]> words = new ArrayList<>();
        for (String[] row : FLAVOURS) {
            for (int i = 2; i < row.length; i++) words.add(new String[]{row[i], row[0], row[1]});
        }
        words.sort((a, b) -> b[0].length() - a[0].length());
        for (String[] w : words) {
            String needle = " " + w[0] + " ";
            String plural = " " + w[0] + "s ";
            String nl = " " + w[0] + "en ";
            int at = text.indexOf(needle);
            if (at < 0) at = text.indexOf(plural);
            if (at < 0) at = text.indexOf(nl);
            if (at < 0) continue;
            families.add(w[1]);
            subs.add(w[2]);
            // Blank it out so a shorter word inside it isn't counted again.
            text = text.replace(needle, " ").replace(plural, " ").replace(nl, " ");
        }
    }

    // ---- where coffee grows --------------------------------------------------------------------

    private static final Map<String, String> CONTINENT = new HashMap<>();
    private static final Map<String, String[]> SIMILAR = new HashMap<>();
    private static final Map<String, String> CHARACTER = new HashMap<>();

    static {
        for (String c : new String[]{"Ethiopia", "Kenya", "Rwanda", "Burundi", "Tanzania", "Uganda", "DR Congo", "Malawi", "Zambia", "Zimbabwe"}) CONTINENT.put(c, "East Africa");
        CONTINENT.put("Cameroon", "West & Central Africa");
        CONTINENT.put("Yemen", "Arabia");
        for (String c : new String[]{"Mexico", "Guatemala", "Honduras", "El Salvador", "Nicaragua", "Costa Rica", "Panama"}) CONTINENT.put(c, "Central America");
        for (String c : new String[]{"Haiti", "Jamaica", "Dominican Republic", "Cuba", "Puerto Rico"}) CONTINENT.put(c, "Caribbean");
        for (String c : new String[]{"Colombia", "Brazil", "Peru", "Bolivia", "Ecuador", "Venezuela"}) CONTINENT.put(c, "South America");
        for (String c : new String[]{"India", "Indonesia", "Papua New Guinea", "Vietnam", "China", "Myanmar", "Thailand", "Laos", "Timor-Leste", "Philippines", "Taiwan", "Nepal", "Hawaii"}) CONTINENT.put(c, "Asia & Pacific");

        SIMILAR.put("Ethiopia", new String[]{"Kenya", "Rwanda", "Burundi"});
        SIMILAR.put("Kenya", new String[]{"Ethiopia", "Rwanda", "Tanzania"});
        SIMILAR.put("Rwanda", new String[]{"Burundi", "Kenya", "DR Congo"});
        SIMILAR.put("Burundi", new String[]{"Rwanda", "Ethiopia", "DR Congo"});
        SIMILAR.put("Tanzania", new String[]{"Kenya", "Uganda", "Malawi"});
        SIMILAR.put("Uganda", new String[]{"Tanzania", "DR Congo", "Kenya"});
        SIMILAR.put("Colombia", new String[]{"Peru", "Ecuador", "Panama"});
        SIMILAR.put("Peru", new String[]{"Bolivia", "Colombia", "Ecuador"});
        SIMILAR.put("Bolivia", new String[]{"Peru", "Ecuador", "Colombia"});
        SIMILAR.put("Ecuador", new String[]{"Colombia", "Peru", "Bolivia"});
        SIMILAR.put("Brazil", new String[]{"Nicaragua", "Honduras", "India"});
        SIMILAR.put("Guatemala", new String[]{"El Salvador", "Honduras", "Costa Rica"});
        SIMILAR.put("Honduras", new String[]{"Guatemala", "Nicaragua", "El Salvador"});
        SIMILAR.put("El Salvador", new String[]{"Guatemala", "Honduras", "Costa Rica"});
        SIMILAR.put("Nicaragua", new String[]{"Honduras", "Mexico", "Brazil"});
        SIMILAR.put("Costa Rica", new String[]{"Panama", "Guatemala", "El Salvador"});
        SIMILAR.put("Panama", new String[]{"Costa Rica", "Colombia", "Guatemala"});
        SIMILAR.put("Mexico", new String[]{"Guatemala", "Nicaragua", "Honduras"});
        SIMILAR.put("Indonesia", new String[]{"Papua New Guinea", "Timor-Leste", "India"});
        SIMILAR.put("Papua New Guinea", new String[]{"Indonesia", "Timor-Leste", "Colombia"});
        SIMILAR.put("India", new String[]{"Indonesia", "Brazil", "Papua New Guinea"});
        SIMILAR.put("Yemen", new String[]{"Ethiopia", "Kenya", "Burundi"});

        CHARACTER.put("Ethiopia", "floral and bright");
        CHARACTER.put("Kenya", "juicy, with berry and blackcurrant");
        CHARACTER.put("Rwanda", "bright and sweet");
        CHARACTER.put("Burundi", "bright and sweet");
        CHARACTER.put("Tanzania", "bright and fruity");
        CHARACTER.put("Uganda", "full and fruity");
        CHARACTER.put("DR Congo", "fruity and round");
        CHARACTER.put("Colombia", "balanced and sweet");
        CHARACTER.put("Peru", "soft, sweet and nutty");
        CHARACTER.put("Bolivia", "sweet and clean");
        CHARACTER.put("Ecuador", "sweet and floral");
        CHARACTER.put("Brazil", "nutty and chocolatey");
        CHARACTER.put("Guatemala", "chocolatey with some fruit");
        CHARACTER.put("Honduras", "sweet and fruity");
        CHARACTER.put("El Salvador", "sweet and round");
        CHARACTER.put("Nicaragua", "sweet and nutty");
        CHARACTER.put("Costa Rica", "clean and bright");
        CHARACTER.put("Panama", "floral and delicate");
        CHARACTER.put("Mexico", "soft, nutty and spiced");
        CHARACTER.put("Indonesia", "earthy and full");
        CHARACTER.put("Papua New Guinea", "fruity and full");
        CHARACTER.put("India", "full and spicy");
        CHARACTER.put("Timor-Leste", "sweet and earthy");
    }

    // ---- working it out ------------------------------------------------------------------------

    public static Profile of(List<Bean> beans) {
        Profile p = new Profile();
        List<Coffee> all = coffees(beans);
        p.coffees = all.size();
        for (Coffee c : all) if (c.score > 0) p.rated++;
        if (!p.ready()) return p;

        Section where = p.origins(all);
        Section taste = p.flavourSection(all);
        Section kind = p.kinds(all);
        Section brew = p.brewing(beans);
        Section drinkLike = p.drinkVersusLike(all);
        p.summarise(all);
        p.suggest(all);

        p.sections.add(where);
        p.sections.add(taste);
        p.sections.add(drinkLike);
        p.sections.add(kind);
        p.sections.add(brew);
        return p;
    }

    /** Groups coffees by a word and averages their scores, most coffees first. */
    static List<Part> group(List<Coffee> all, java.util.function.Function<Coffee, Iterable<String>> by) {
        Map<String, double[]> m = new LinkedHashMap<>();   // label → {count, scoreSum, rated}
        for (Coffee c : all) {
            for (String label : by.apply(c)) {
                if (label == null || label.trim().isEmpty()) continue;
                double[] v = m.computeIfAbsent(label.trim(), k -> new double[3]);
                v[0]++;
                if (c.score > 0) { v[1] += c.score; v[2]++; }
            }
        }
        List<Part> out = new ArrayList<>();
        for (Map.Entry<String, double[]> e : m.entrySet()) {
            double[] v = e.getValue();
            out.add(new Part(e.getKey(), (int) v[0], v[2] > 0 ? v[1] / v[2] : 0, (int) v[2]));
        }
        out.sort((a, b) -> a.count != b.count ? b.count - a.count : Double.compare(b.score, a.score));
        return out;
    }

    static Iterable<String> one(String s) {
        return Collections.singletonList(s);
    }

    /**
     * The part you rate highest. One rated coffee is thin evidence, so parts with two or more
     * rated coffees come first; ties go to the one you have had more.
     */
    static Part best(List<Part> parts) {
        Part sure = best(parts, 2);
        return sure != null ? sure : best(parts, 1);
    }

    static Part best(List<Part> parts, int minRated) {
        Part best = null;
        for (Part p : parts) {
            if (p.rated < minRated) continue;
            if (best == null || p.score > best.score + 1e-9 || (Math.abs(p.score - best.score) < 1e-9 && p.count > best.count)) best = p;
        }
        return best;
    }

    static String stars(double s) {
        return String.format(Locale.getDefault(), "★ %.1f", s);
    }

    /** "★ 4.3", with "from 1 coffee" when it rests on one. */
    static String rating(Part p) {
        return stars(p.score) + (p.rated == 1 ? ", from 1 coffee" : "");
    }

    private Section origins(List<Coffee> all) {
        Section s = new Section("Where your coffee grows");
        List<Part> countries = group(all, c -> one(c.country));
        s.parts.addAll(countries);
        s.total = all.size();
        List<Part> continents = group(all, c -> one(CONTINENT.getOrDefault(c.country, c.country.isEmpty() ? "" : "Elsewhere")));
        if (!continents.isEmpty()) {
            StringBuilder b = new StringBuilder("Mostly ");
            b.append(continents.get(0).label);
            if (continents.size() > 1) b.append(", then ").append(continents.get(1).label);
            b.append('.');
            int countryCount = countries.size();
            b.append(" ").append(countryCount).append(countryCount == 1 ? " country" : " countries").append(" so far.");
            s.lines.add(b.toString());
        }
        Part liked = best(countries);
        if (liked != null && countries.size() > 1) s.lines.add("You rate " + liked.label + " highest (" + rating(liked) + ").");

        // Altitude: the middle half of your coffees, and whether higher-grown ones score better.
        List<Double> heights = new ArrayList<>();
        for (Coffee c : all) if (c.altitude > 0) heights.add(c.altitude);
        if (heights.size() >= 2) {
            Collections.sort(heights);
            double lo = heights.get(heights.size() / 4), hi = heights.get((heights.size() * 3) / 4);
            double mid = heights.get(heights.size() / 2);
            long l100 = Math.round(lo / 100) * 100, h100 = Math.round(hi / 100) * 100;
            s.lines.add(l100 == h100 ? "Usually grown around " + l100 + " m."
                    : "Usually grown at " + l100 + "–" + h100 + " m.");
            double upSum = 0, downSum = 0;
            int up = 0, down = 0;
            for (Coffee c : all) {
                if (c.altitude <= 0 || c.score <= 0) continue;
                if (c.altitude >= mid) { upSum += c.score; up++; } else { downSum += c.score; down++; }
            }
            if (up >= 2 && down >= 2 && Math.abs(upSum / up - downSum / down) >= 0.4) {
                boolean higher = upSum / up > downSum / down;
                s.lines.add("You rate " + (higher ? "higher" : "lower") + "-grown beans higher: "
                        + stars(higher ? upSum / up : downSum / down) + " against " + stars(higher ? downSum / down : upSum / up) + ".");
            }
        }
        return s;
    }

    private Section flavourSection(List<Coffee> all) {
        Section s = new Section("Your flavours");
        List<Coffee> withNotes = new ArrayList<>();
        for (Coffee c : all) if (!c.families.isEmpty()) withNotes.add(c);
        s.total = withNotes.size();
        if (withNotes.isEmpty()) {
            s.lines.add("None of your coffees has tasting notes yet. Add the roaster's notes to a coffee "
                    + "(Fetch often finds them) and your flavours show here.");
            return s;
        }
        List<Part> families = group(withNotes, c -> c.families);
        for (Part f : families) {
            List<Part> subs = group(withNotes, c -> {
                List<String> mine = new ArrayList<>();
                for (String sub : c.flavours) if (familyOf(sub).equals(f.label)) mine.add(sub);
                return mine;
            });
            for (int i = 0; i < Math.min(3, subs.size()); i++) f.detail.add(subs.get(i).label);
        }
        s.parts.addAll(families);
        Part first = families.get(0);
        String lean = "You lean towards " + first.label.toLowerCase(Locale.ROOT)
                + (families.size() > 1 && families.get(1).count * 2 >= first.count ? " and " + families.get(1).label.toLowerCase(Locale.ROOT) : "");
        if (!first.detail.isEmpty() && !first.detail.get(0).equalsIgnoreCase(first.label)) {
            lean += ", mostly " + String.join(" and ", first.detail.subList(0, Math.min(2, first.detail.size())));
        }
        s.lines.add(lean + ".");
        Part liked = best(families);
        if (liked != null && liked.rated >= 2 && !liked.label.equals(first.label) && liked.score >= first.score + 0.3) {
            s.lines.add("But the coffees you rate highest are " + liked.label.toLowerCase(Locale.ROOT) + " (" + rating(liked) + ").");
        }
        if (withNotes.size() < all.size()) {
            int missing = all.size() - withNotes.size();
            s.lines.add(missing + (missing == 1 ? " coffee has" : " coffees have") + " no tasting notes, so " + (missing == 1 ? "it isn't" : "they aren't") + " counted here.");
        }
        return s;
    }

    static String familyOf(String sub) {
        for (String[] row : FLAVOURS) if (row[1].equals(sub)) return row[0];
        return "";
    }

    private Section kinds(List<Coffee> all) {
        Section s = new Section("Process, roast and variety");
        s.total = all.size();
        List<Part> processes = group(all, c -> one(c.process));
        List<Part> roasts = group(all, c -> one(c.roast));
        List<Part> varieties = group(all, c -> c.varieties);
        line(s, "Process", processes);
        line(s, "Roast", roasts);
        line(s, "Variety", varieties);
        s.parts.addAll(processes);
        return s;
    }

    private static void line(Section s, String what, List<Part> parts) {
        if (parts.isEmpty()) return;
        StringBuilder b = new StringBuilder(what).append(": ");
        for (int i = 0; i < Math.min(4, parts.size()); i++) {
            Part p = parts.get(i);
            if (i > 0) b.append(" · ");
            b.append(p.label).append(" ").append(p.count);
            if (p.rated > 0) b.append(" (").append(stars(p.score)).append(")");
        }
        s.lines.add(b.toString());
    }

    /** What you have most against what you rate highest, for each thing it can differ on. */
    private Section drinkVersusLike(List<Coffee> all) {
        Section s = new Section("What you drink and what you like");
        s.total = all.size();
        int before = s.lines.size();
        List<String> agree = new ArrayList<>();
        compare(s, agree, "country", group(all, c -> one(c.country)), "coffees from ");
        compare(s, agree, "process", group(all, c -> one(c.process)), "");
        compare(s, agree, "roast", group(all, c -> one(c.roast)), "");
        List<Coffee> withNotes = new ArrayList<>();
        for (Coffee c : all) if (!c.families.isEmpty()) withNotes.add(c);
        compare(s, agree, "flavour", group(withNotes, c -> c.families), "");
        if (!agree.isEmpty()) {
            s.lines.add((s.lines.size() > before ? "Where they agree, what you buy most is what you rate highest: "
                    : "What you buy most is also what you rate highest: ") + String.join(", ", agree) + ".");
        }
        if (s.lines.size() == before) {
            s.lines.add(rated < 2 ? "Rate your brews (★ on each brew) and this shows where what you like differs from what you buy."
                    : "What you buy most is also what you rate highest. You know what you like.");
        }
        return s;
    }

    private void compare(Section s, List<String> agree, String what, List<Part> parts, String prefix) {
        if (parts.size() < 2) return;
        Part most = parts.get(0);
        // Only a claim both sides can carry: two or more rated coffees in each.
        Part liked = best(parts, 2);
        if (liked == null) return;
        if (liked.label.equals(most.label)) {
            String l = lower(what, most.label);
            agree.add(what.equals("roast") ? l + " roasts" : what.equals("process") ? l + " coffees" : l);
            return;
        }
        if (most.rated < 2) return;
        String m = lower(what, most.label), l = lower(what, liked.label);
        s.lines.add("You buy mostly " + prefix + m + (prefix.isEmpty() ? " " + noun(what) : "") + " (" + most.count + "), but rate "
                + prefix + l + (prefix.isEmpty() ? " " + noun(what) : "") + " higher: " + stars(liked.score)
                + " against " + stars(most.score) + ".");
    }

    private static String lower(String what, String label) {
        return what.equals("country") ? label : label.toLowerCase(Locale.ROOT);
    }

    private static String noun(String what) {
        switch (what) {
            case "process": return "coffees";
            case "roast": return "roasts";
            case "flavour": return "coffees";
            default: return "";
        }
    }

    private Section brewing(List<Bean> beans) {
        Section s = new Section("How you brew");
        Map<String, Integer> methods = new LinkedHashMap<>();
        Map<String, List<Double>> ratios = new HashMap<>(), temps = new HashMap<>();
        int noted = 0, sour = 0, bitter = 0, balanced = 0, weak = 0, strong = 0, brews = 0, shots = 0, soups = 0;
        for (Bean b : beans) {
            List<Brew> list = new ArrayList<>(b.brews);
            if (list.isEmpty() && !b.method.isEmpty()) list.add(b.recipe());
            for (Brew r : list) {
                if (r.method.isEmpty()) continue;
                brews++;
                methods.merge(r.method, 1, Integer::sum);
                if (r.method.equals(Methods.ESPRESSO.name)) shots++;
                if (Methods.isSoup(r)) soups++;
                double d = Bean.firstNumber(r.dose), w = Bean.firstNumber(r.water), t = Bean.firstNumber(r.temp);
                if (d > 0 && w > 0) ratios.computeIfAbsent(r.method, k -> new ArrayList<>()).add(w / d);
                if (t > 0) temps.computeIfAbsent(r.method, k -> new ArrayList<>()).add(t);
                if (!r.taste.isEmpty()) {
                    noted++;
                    if (r.taste.equals("Sour")) sour++;
                    else if (r.taste.equals("Bitter")) bitter++;
                    else balanced++;
                }
                if (r.strength.equals("Weak")) weak++;
                if (r.strength.equals("Strong")) strong++;
            }
        }
        s.total = brews;
        List<Map.Entry<String, Integer>> sorted = new ArrayList<>(methods.entrySet());
        sorted.sort((a, b) -> b.getValue() - a.getValue());
        for (Map.Entry<String, Integer> e : sorted) s.parts.add(new Part(e.getKey(), e.getValue(), 0, 0));
        if (sorted.isEmpty()) {
            s.lines.add("No brews logged yet. Press + Log a brew on a coffee each time you make it.");
            return s;
        }
        String main = sorted.get(0).getKey();
        Methods.Method m = Methods.get(main);
        boolean soup = main.equals(Methods.ESPRESSO.name) && soups * 2 > shots;
        StringBuilder b = new StringBuilder("Mostly ").append(main.toLowerCase(Locale.ROOT)).append(soup ? " as soup shots" : "");
        Double r = median(ratios.get(main));
        if (r != null) b.append(", usually 1:").append(Methods.number(r));
        Double t = m.hasTemp ? median(temps.get(main)) : null;
        if (t != null) b.append(" at ").append(Math.round(t)).append(" °C");
        b.append('.');
        s.lines.add(b.toString());
        if (noted >= 3) {
            if (sour * 2 > noted) {
                s.lines.add("Your cups often land sour (" + sour + " of " + noted + "): you tend to under-extract. "
                        + (soup ? "Try a longer shot or hotter water." : main.equals(Methods.ESPRESSO.name) ? "Try a finer grind or a longer shot." : "Try a finer grind or hotter water."));
            } else if (bitter * 2 > noted) {
                s.lines.add("Your cups often land bitter (" + bitter + " of " + noted + "): you tend to over-extract. "
                        + (main.equals(Methods.ESPRESSO.name) ? "Try a coarser grind or a shorter shot." : "Try a coarser grind or slightly cooler water."));
            } else if (balanced * 2 >= noted) {
                s.lines.add("Most of your cups land balanced (" + balanced + " of " + noted + "). Well dialled in.");
            } else {
                s.lines.add("Your cups land all over the compass (" + sour + " sour, " + balanced + " balanced, " + bitter + " bitter): each new bag needs its own dialling in.");
            }
            if (weak * 2 > noted) s.lines.add("They are often weak: use a little more coffee for the same water.");
            else if (strong * 2 > noted) s.lines.add("They are often strong: use a little more water for the same coffee.");
        } else {
            s.lines.add("Tap the taste compass on a few brews to see where your cups usually land.");
        }
        return s;
    }

    static Double median(List<Double> v) {
        if (v == null || v.isEmpty()) return null;
        List<Double> s = new ArrayList<>(v);
        Collections.sort(s);
        int n = s.size();
        return n % 2 == 1 ? s.get(n / 2) : (s.get(n / 2 - 1) + s.get(n / 2)) / 2;
    }

    // ---- summary and type ----------------------------------------------------------------------

    private void summarise(List<Coffee> all) {
        // Weigh what you like more than what you merely bought: a coffee counts 1, plus its score.
        Map<String, Double> fam = new HashMap<>();
        Map<String, Double> proc = new HashMap<>(), roastW = new HashMap<>(), cont = new HashMap<>();
        double altSum = 0, altW = 0;
        for (Coffee c : all) {
            double w = 1 + (c.score > 0 ? (c.score - 3) : 0);
            if (w <= 0) w = 0.25;
            for (String f : c.families) fam.merge(f, w, Double::sum);
            if (!c.process.isEmpty()) proc.merge(c.process, w, Double::sum);
            if (!c.roast.isEmpty()) roastW.merge(c.roast, w, Double::sum);
            String k = CONTINENT.get(c.country);
            if (k != null) cont.merge(k, w, Double::sum);
            if (c.altitude > 0) { altSum += c.altitude * w; altW += w; }
        }
        String f1 = topKey(fam), f2 = secondKey(fam, f1);
        String pr = topKey(proc), ro = topKey(roastW), co = topKey(cont);

        type = typeOf(f1, f2, pr, ro, all);

        List<String> words = new ArrayList<>();
        if (!f1.isEmpty()) words.add(adjective(f1) + (f2.isEmpty() ? "" : " and " + adjective(f2)));
        if (!ro.isEmpty()) words.add(ro.toLowerCase(Locale.ROOT) + "-roasted");
        if (!pr.isEmpty()) words.add(pr.toLowerCase(Locale.ROOT));
        StringBuilder b = new StringBuilder(PageReader.cap(String.join(", ", words).isEmpty() ? "Coffees" : String.join(", ", words) + " coffees"));
        if (!co.isEmpty()) b.append(" from ").append(co.equals("Asia & Pacific") ? "Asia and the Pacific" : co);
        if (altW > 0) b.append(", grown around ").append(Math.round(altSum / altW / 100) * 100).append(" m");
        b.append('.');
        summary = b.toString().replace(", coffees", " coffees");
    }

    private static String typeOf(String f1, String f2, String process, String roast, List<Coffee> all) {
        Set<String> countries = new LinkedHashSet<>();
        for (Coffee c : all) if (!c.country.isEmpty()) countries.add(c.country);
        boolean funky = process.equals("Anaerobic") || process.equals("Carbonic maceration") || f1.equals("Winey & fermented");
        if (funky) return "Funky & fermented";
        if (f1.equals("Fruity") && (f2.equals("Floral") || roast.equals("Light"))) return "Bright & fruity";
        if (f1.equals("Floral") || f1.equals("Tea-like & herbal")) return "Delicate & floral";
        if (f1.equals("Fruity")) return "Juicy & fruity";
        if ((f1.equals("Sweet") || f1.equals("Nutty")) && (roast.equals("Medium") || roast.equals("Dark"))) return "Sweet & comforting";
        if (f1.equals("Sweet") || f1.equals("Nutty")) return "Sweet & balanced";
        if (f1.equals("Spicy")) return "Warm & spiced";
        if (f1.equals("Roasty & earthy")) return "Bold & earthy";
        if (countries.size() >= 5) return "Curious explorer";
        return "Still exploring";
    }

    private static String adjective(String family) {
        switch (family) {
            case "Fruity": return "fruity";
            case "Floral": return "floral";
            case "Sweet": return "sweet";
            case "Nutty": return "nutty";
            case "Spicy": return "spiced";
            case "Winey & fermented": return "winey";
            case "Tea-like & herbal": return "tea-like";
            case "Roasty & earthy": return "earthy";
            default: return family.toLowerCase(Locale.ROOT);
        }
    }

    private static String topKey(Map<String, Double> m) {
        String best = "";
        double v = -1;
        for (Map.Entry<String, Double> e : m.entrySet()) if (e.getValue() > v) { v = e.getValue(); best = e.getKey(); }
        return best;
    }

    private static String secondKey(Map<String, Double> m, String first) {
        double top = m.getOrDefault(first, 0.0);
        String best = "";
        double v = -1;
        for (Map.Entry<String, Double> e : m.entrySet()) {
            if (e.getKey().equals(first)) continue;
            if (e.getValue() > v) { v = e.getValue(); best = e.getKey(); }
        }
        return v >= top * 0.6 ? best : "";   // only when it is nearly as strong
    }

    // ---- what to try next ----------------------------------------------------------------------

    private void suggest(List<Coffee> all) {
        Set<String> had = new LinkedHashSet<>();
        Set<String> processes = new LinkedHashSet<>();
        Set<String> roasts = new LinkedHashSet<>();
        for (Coffee c : all) {
            if (!c.country.isEmpty()) had.add(c.country);
            if (!c.process.isEmpty()) processes.add(c.process);
            if (!c.roast.isEmpty()) roasts.add(c.roast);
        }
        List<Part> countries = group(all, c -> one(c.country));
        Part fav = best(countries);
        if (fav != null && fav.score >= 3.5 && SIMILAR.containsKey(fav.label)) {
            for (String next : SIMILAR.get(fav.label)) {
                if (had.contains(next)) continue;
                String what = CHARACTER.get(next);
                tryNext.add("You rate " + fav.label + " highest (" + rating(fav) + "). Try " + next + (what != null ? ": often " + what + "." : "."));
                break;
            }
        }
        List<Part> procParts = group(all, c -> one(c.process));
        Part favProc = best(procParts);
        if (favProc != null && favProc.score >= 3.5) {
            if (favProc.label.equals("Washed") && !processes.contains("Honey")) {
                tryNext.add("You like washed coffees. A honey process sits between washed and natural: as clean, a little sweeter and rounder.");
            } else if (favProc.label.equals("Natural") && !processes.contains("Anaerobic")) {
                tryNext.add("You like naturals. An anaerobic coffee takes that fruitiness further, often winey or tropical.");
            } else if (favProc.label.equals("Honey") && !processes.contains("Natural")) {
                tryNext.add("You like honey process. A natural takes the fruit and sweetness further.");
            }
        }
        if (roasts.size() == 1 && roasts.contains("Light")) {
            tryNext.add("All your coffees so far were light roasts. A medium roast of a coffee you liked shows the same beans sweeter and heavier.");
        } else if (roasts.size() == 1 && (roasts.contains("Dark") || roasts.contains("Medium"))) {
            tryNext.add("All your coffees were " + roasts.iterator().next().toLowerCase(Locale.ROOT) + " roasts. A light roast brings out more of where a coffee comes from: fruit and flowers.");
        }
        Set<String> continents = new LinkedHashSet<>();
        for (String c : had) if (CONTINENT.containsKey(c)) continents.add(CONTINENT.get(c));
        if (tryNext.size() < 3 && continents.size() <= 1 && !continents.isEmpty()) {
            String here = continents.iterator().next();
            String away = here.equals("East Africa") ? "Colombia or Guatemala, for something rounder and sweeter"
                    : here.equals("Central America") || here.equals("South America") ? "Ethiopia or Kenya, for something brighter and more floral"
                    : "Colombia or Ethiopia, for a different side of coffee";
            tryNext.add("Everything so far came from " + here + ". Try " + away + ".");
        }
        while (tryNext.size() > 3) tryNext.remove(tryNext.size() - 1);
        if (tryNext.isEmpty()) tryNext.add("Rate a few more brews: suggestions follow from what you rate highest.");
    }

    // For tests and the list of words.
    static List<String> familyNames() {
        Set<String> out = new LinkedHashSet<>();
        for (String[] row : FLAVOURS) out.add(row[0]);
        return new ArrayList<>(out);
    }

    @SuppressWarnings("unused")
    private static List<String> list(String... s) {
        return Arrays.asList(s);
    }
}
