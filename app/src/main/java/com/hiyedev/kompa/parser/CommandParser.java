package com.hiyedev.kompa.parser;

import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Interpreta frases en español sin IA, con reglas.
 *
 * Lista de la compra: "apunta leche en la lista", "añade a la lista pan y huevos",
 * "se ha acabado el café", "quita los huevos de la lista", "qué hay en la lista", "vacía la lista".
 *
 * Agenda: "agenda dentista el jueves a las 6", "recuérdame llamar a mamá mañana a las 10 y media",
 * "cumpleaños de Laura el 3 de enero" (todo el día), "reunión pasado mañana por la tarde".
 *
 * Horas sin "de la mañana/tarde": de 1 a 7 se asume tarde ("a las 6" = 18:00).
 */
public final class CommandParser {

    private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;

    /** Hace que las vocales del patrón acepten también la versión con tilde. */
    static String acc(String regex) {
        StringBuilder sb = new StringBuilder(regex.length() * 2);
        for (char c : regex.toCharArray()) {
            switch (c) {
                case 'a': sb.append("[aá]"); break;
                case 'e': sb.append("[eé]"); break;
                case 'i': sb.append("[ií]"); break;
                case 'o': sb.append("[oó]"); break;
                case 'u': sb.append("[uúü]"); break;
                default: sb.append(c);
            }
        }
        return sb.toString();
    }

    private static Pattern p(String regex) {
        return Pattern.compile(acc(regex), FLAGS);
    }

    static String stripAccents(String s) {
        return s.toLowerCase(Locale.ROOT)
                .replace('á', 'a').replace('é', 'e').replace('í', 'i')
                .replace('ó', 'o').replace('ú', 'u').replace('ü', 'u');
    }

    // ---------- Limpieza ----------
    private static final Pattern WAKE = p("^(?:oye|ok|okey|vale|eh|hola)\\b[\\s,]*(?:asistente\\b[\\s,]*)?");
    private static final Pattern PLEASE = p("[\\s,]*por favor$");
    private static final Pattern PM = Pattern.compile("\\bp\\.\\s?m\\.?", FLAGS);
    private static final Pattern AM = Pattern.compile("\\ba\\.\\s?m\\.?", FLAGS);

    // ---------- Lista de la compra ----------
    private static final String LIST = "(?:la|mi) lista(?: de la compra)?";
    private static final String ADD_VERBS =
            "(?:apuntame|apunta|anotame|anota|añademe|añade|agregame|agrega|ponme|pon|meteme|mete|incluye)";
    private static final String REMOVE_VERBS = "(?:quitame|quita|borrame|borra|eliminame|elimina|saca|tacha)";

    private static final Pattern CLEAR = p("^(?:vacia|borra|limpia|elimina|resetea)(?: toda)? " + LIST + "$");
    private static final Pattern READ = p(
            "^(?:que hay en|que tengo en|leeme|lee|dime|muestrame|ensename|cual es|como esta)(?: la| mi)? lista(?: de la compra)?$"
                    + "|^que (?:tengo|hay) que comprar$");
    private static final Pattern REMOVE_1 = p("^" + REMOVE_VERBS + " (.+?) de " + LIST + "$");
    private static final Pattern REMOVE_2 = p("^" + REMOVE_VERBS + " de " + LIST + ":? (.+)$");
    private static final Pattern ADD_1 = p("^" + ADD_VERBS + "(?: tambien)? (.+?) (?:en|a) " + LIST + "$");
    private static final Pattern ADD_2 = p("^" + ADD_VERBS + " (?:en|a) " + LIST + ":? (.+)$");
    private static final Pattern ADD_3 = p("^(?:hay que comprar|tengo que comprar|necesito comprar|compra|comprar"
            + "|se ha acabado|se han acabado|se acabo|se acabaron|nos falta|nos faltan|no queda|no quedan|falta|faltan) (.+)$");
    private static final Pattern ADD_4 = p("^lista(?: de la compra)?:? (.+)$");
    /** Solo se usa si la frase no es un evento (sin fecha, hora ni "agenda"). */
    private static final Pattern ADD_BARE = p("^" + ADD_VERBS + "(?: tambien)? (.+)$");

    private static final Pattern ITEM_SPLIT = Pattern.compile("\\s*,\\s*|\\s+y\\s+|\\s+e\\s+", FLAGS);
    private static final Pattern ARTICLE = p("^(?:el|la|los|las|un|una|unos|unas|algo de|un poco de|mas|tambien)\\s+");

    // ---------- Horas ----------
    private static final String NUM = "(?:\\d{1,2}|una|uno|dos|tres|cuatro|cinco|seis|siete|ocho|nueve|diez|once|doce)";
    private static final Pattern TIME = p("\\b(?:a|sobre|hacia|para|desde) (?:las|la) (?<h>" + NUM + ")"
            + "(?:(?::|\\.|h)(?<m>\\d{2})| y (?<y>media|cuarto|\\d{1,2})| menos (?<n>cuarto|\\d{1,2}))?"
            + "(?: ?(?:h|horas))?"
            + "(?: ?(?<p>am|pm)\\b| (?:de|por) la (?<d>mañana|tarde|noche)| de la (?<z>madrugada))?");
    private static final Pattern BARE_TIME = p("\\b(?<h>\\d{1,2}):(?<m>\\d{2})\\b"
            + "(?: ?(?<p>am|pm)\\b| (?:de|por) la (?<d>mañana|tarde|noche))?");
    private static final Pattern PART_OF_DAY = p("\\b(?:por|de|a) la (?<d>mañana|tarde|noche)\\b"
            + "|\\besta (?<k>mañana|tarde|noche)\\b|\\b(?:a|al) (?<q>mediodia)\\b");

    // ---------- Fechas ----------
    private static final String MONTHS =
            "enero|febrero|marzo|abril|mayo|junio|julio|agosto|septiembre|setiembre|octubre|noviembre|diciembre";
    private static final Pattern D_DAY_MONTH = p("\\b(?:el )?(?:dia )?(?<d>\\d{1,2}) de (?<m>" + MONTHS + ")(?: de (?<y>\\d{4}))?\\b");
    private static final Pattern D_NUMERIC = p("\\b(?:el )?(?<d>\\d{1,2})/(?<m>\\d{1,2})(?:/(?<y>\\d{2,4}))?\\b");
    private static final Pattern D_IN = p("\\b(?:dentro de|en) (?<n>\\d+|un|una|dos|tres|cuatro|cinco|seis|siete) (?<x>dias?|semanas?)\\b");
    private static final Pattern D_NEXT_WEEK = p("\\b(?:la )?(?:semana que viene|proxima semana)\\b");
    private static final Pattern D_AFTER_TOMORROW = p("\\bpasado mañana\\b");
    private static final Pattern D_TOMORROW = p("\\bmañana\\b");
    private static final Pattern D_TODAY = p("\\bhoy\\b");
    private static final Pattern D_WEEKDAY = p("\\b(?:el |este |el proximo |este proximo )?"
            + "(?<w>lunes|martes|miercoles|jueves|viernes|sabado|domingo)(?: que viene| proximo)?\\b");
    private static final Pattern D_DAY = p("\\bel (?:dia )?(?<d>\\d{1,2})\\b");

    // ---------- Título del evento ----------
    private static final Pattern EVENT_HINT = p("\\b(?:agenda|agendame|agendar|recuerdame|avisame|cita|evento|reunion|recordatorio)\\b");
    private static final Pattern IN_AGENDA = p("\\s(?:en|a) (?:la|mi) agenda\\b");
    private static final Pattern LEAD = p("^(?:(?:agendame|agendar|agenda|apuntame|apunta|anotame|anota|ponme|pon|añademe|añade|meteme|mete|creame|crea|guardame|guarda)\\s+)?(?:en|a) (?:la|mi) agenda\\b"
            + "|^(?:agendame|agendar|agenda|recuerdame|avisame|ponme|pon|creame|crea|guardame|guarda|apuntame|apunta|anotame|anota|añademe|añade|tengo|hay"
            + "|que|de|para|un|una|el|la|los|las|y|evento|recordatorio)\\b");
    private static final Pattern TRAIL = p("\\s+(?:el|la|los|las|a|para|de|y|que|en|sobre|hacia|desde|con|por|tengo)$");

    private static final Map<String, Integer> NUMBERS = new HashMap<>();
    private static final Map<String, Integer> MONTH_NUM = new HashMap<>();
    private static final Map<String, DayOfWeek> WEEKDAYS = new HashMap<>();

    static {
        String[] n = {"uno", "dos", "tres", "cuatro", "cinco", "seis", "siete", "ocho", "nueve", "diez", "once", "doce"};
        for (int i = 0; i < n.length; i++) NUMBERS.put(n[i], i + 1);
        NUMBERS.put("una", 1);
        NUMBERS.put("un", 1);
        String[] m = {"enero", "febrero", "marzo", "abril", "mayo", "junio", "julio", "agosto",
                "septiembre", "octubre", "noviembre", "diciembre"};
        for (int i = 0; i < m.length; i++) MONTH_NUM.put(m[i], i + 1);
        MONTH_NUM.put("setiembre", 9);
        String[] w = {"lunes", "martes", "miercoles", "jueves", "viernes", "sabado", "domingo"};
        for (int i = 0; i < w.length; i++) WEEKDAYS.put(w[i], DayOfWeek.of(i + 1));
    }

    public Command parse(String input, LocalDateTime now) {
        String raw = input == null ? "" : input;
        String s = clean(raw);
        if (s.isEmpty()) return Command.simple(Command.Type.UNKNOWN, raw);

        Command list = parseList(s, raw);
        if (list != null) return list;

        Command event = parseEvent(s, raw, now);
        if (event.type == Command.Type.UNKNOWN) {
            // "apunta garrafa de agua": verbo de apuntar sin fecha, hora ni agenda → a la lista.
            Matcher m = ADD_BARE.matcher(s);
            if (m.matches()) {
                List<String> items = splitItems(m.group(1));
                if (!items.isEmpty()) return Command.items(Command.Type.ADD_ITEMS, items, raw);
            }
        }
        return event;
    }

    // =====================================================================

    private static String clean(String raw) {
        String s = raw.trim().replaceAll("\\s+", " ");
        s = PM.matcher(s).replaceAll("pm");
        s = AM.matcher(s).replaceAll("am");
        s = s.replaceAll("[¿?¡!]", "").replaceAll("[.;]+$", "").trim();
        s = WAKE.matcher(s).replaceFirst("");
        s = PLEASE.matcher(s).replaceFirst("");
        return s.trim();
    }

    private static Command parseList(String s, String raw) {
        if (CLEAR.matcher(s).matches()) return Command.simple(Command.Type.CLEAR_LIST, raw);
        if (READ.matcher(s).matches()) return Command.simple(Command.Type.READ_LIST, raw);

        for (Pattern pat : new Pattern[]{REMOVE_1, REMOVE_2}) {
            Matcher m = pat.matcher(s);
            if (m.matches()) {
                List<String> items = splitItems(m.group(1));
                if (!items.isEmpty()) return Command.items(Command.Type.REMOVE_ITEMS, items, raw);
            }
        }
        for (Pattern pat : new Pattern[]{ADD_1, ADD_2, ADD_3, ADD_4}) {
            Matcher m = pat.matcher(s);
            if (m.matches()) {
                List<String> items = splitItems(m.group(1));
                if (!items.isEmpty()) return Command.items(Command.Type.ADD_ITEMS, items, raw);
            }
        }
        return null;
    }

    static List<String> splitItems(String text) {
        List<String> out = new ArrayList<>();
        for (String part : ITEM_SPLIT.split(text)) {
            String item = ARTICLE.matcher(part.trim()).replaceFirst("").trim();
            if (!item.isEmpty()) out.add(capitalize(item));
        }
        return out;
    }

    // =====================================================================

    private Command parseEvent(String input, String raw, LocalDateTime now) {
        LocalDate today = now.toLocalDate();
        String s = " " + input + " ";
        LocalTime time = null;
        LocalDate date = null;

        // 1) Hora explícita
        Matcher m = TIME.matcher(s);
        if (m.find()) {
            time = buildTime(group(m, "h"), group(m, "m"), group(m, "y"), group(m, "n"), periodOf(m));
            s = cut(s, m);
        } else {
            m = BARE_TIME.matcher(s);
            if (m.find()) {
                time = buildTime(group(m, "h"), group(m, "m"), null, null, periodOf(m));
                s = cut(s, m);
            }
        }

        // 2) Momento del día suelto ("por la tarde", "esta noche", "a mediodía")
        m = PART_OF_DAY.matcher(s);
        if (m.find()) {
            String part = group(m, "d");
            String thisPart = group(m, "k");
            if (thisPart != null) {
                part = thisPart;
                date = today;
            }
            if (group(m, "q") != null) part = "mediodia";
            if (time == null) time = defaultTimeFor(stripAccents(part));
            s = cut(s, m);
        }

        // 3) Fecha
        if (date == null) {
            DateHit hit = findDate(s, today);
            if (hit != null) {
                date = hit.date;
                s = hit.rest;
            }
        }

        String title = buildTitle(s);
        boolean hint = EVENT_HINT.matcher(input).find();

        if (date == null && time == null) {
            return hint ? Command.missingDate(title, raw) : Command.simple(Command.Type.UNKNOWN, raw);
        }
        if (date == null) {
            date = LocalDateTime.of(today, time).isAfter(now) ? today : today.plusDays(1);
        }
        return Command.event(title, date, time, raw);
    }

    private static String group(Matcher m, String name) {
        try {
            return m.group(name);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static String periodOf(Matcher m) {
        String p = group(m, "p");
        if (p != null) return p.toLowerCase(Locale.ROOT);
        String d = group(m, "d");
        if (d != null) return stripAccents(d);
        String z = group(m, "z");
        if (z != null) return "madrugada";
        return null;
    }

    private static String cut(String s, Matcher m) {
        return s.substring(0, m.start()) + " " + s.substring(m.end());
    }

    private static int toNumber(String s) {
        String k = stripAccents(s);
        Integer n = NUMBERS.get(k);
        return n != null ? n : Integer.parseInt(k);
    }

    static LocalTime buildTime(String h, String mm, String plus, String minus, String period) {
        try {
            int hour = toNumber(h);
            int minute = 0;
            if (mm != null) {
                minute = Integer.parseInt(mm);
            } else if (plus != null) {
                String k = stripAccents(plus);
                minute = k.equals("media") ? 30 : k.equals("cuarto") ? 15 : Integer.parseInt(k);
            } else if (minus != null) {
                String k = stripAccents(minus);
                hour -= 1;
                minute = 60 - (k.equals("cuarto") ? 15 : Integer.parseInt(k));
            }
            if (hour == 0 && !"madrugada".equals(period) && !"am".equals(period)) hour = 12;

            if (period == null) {
                if (hour >= 1 && hour <= 7) hour += 12;
            } else {
                switch (period) {
                    case "pm":
                    case "tarde":
                        if (hour < 12) hour += 12;
                        break;
                    case "noche":
                        if (hour == 12) hour = 0;
                        else if (hour >= 6 && hour < 12) hour += 12;
                        break;
                    case "am":
                        if (hour == 12) hour = 0;
                        break;
                    default: // mañana, madrugada
                        break;
                }
            }
            if (hour < 0 || hour > 23 || minute < 0 || minute > 59) return null;
            return LocalTime.of(hour, minute);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static LocalTime defaultTimeFor(String part) {
        switch (part) {
            case "mañana": return LocalTime.of(9, 0);
            case "mediodia": return LocalTime.of(12, 0);
            case "tarde": return LocalTime.of(17, 0);
            case "noche": return LocalTime.of(21, 0);
            default: return null;
        }
    }

    private static final class DateHit {
        final LocalDate date;
        final String rest;

        DateHit(LocalDate date, String rest) {
            this.date = date;
            this.rest = rest;
        }
    }

    private static DateHit findDate(String s, LocalDate today) {
        Matcher m;
        try {
            m = D_DAY_MONTH.matcher(s);
            if (m.find()) {
                int day = Integer.parseInt(m.group("d"));
                int month = MONTH_NUM.get(stripAccents(m.group("m")));
                String y = m.group("y");
                LocalDate d = LocalDate.of(y != null ? Integer.parseInt(y) : today.getYear(), month, day);
                if (y == null && d.isBefore(today)) d = d.plusYears(1);
                return new DateHit(d, cut(s, m));
            }
            m = D_NUMERIC.matcher(s);
            if (m.find()) {
                int day = Integer.parseInt(m.group("d"));
                int month = Integer.parseInt(m.group("m"));
                String y = m.group("y");
                int year = y == null ? today.getYear() : (y.length() == 2 ? 2000 + Integer.parseInt(y) : Integer.parseInt(y));
                LocalDate d = LocalDate.of(year, month, day);
                if (y == null && d.isBefore(today)) d = d.plusYears(1);
                return new DateHit(d, cut(s, m));
            }
        } catch (DateTimeException | NumberFormatException e) {
            // fecha imposible ("31 de febrero"): se ignora y se prueban los demás patrones
        }
        m = D_IN.matcher(s);
        if (m.find()) {
            int n = toNumber(m.group("n"));
            boolean weeks = stripAccents(m.group("x")).startsWith("semana");
            return new DateHit(today.plusDays(weeks ? 7L * n : n), cut(s, m));
        }
        m = D_NEXT_WEEK.matcher(s);
        if (m.find()) return new DateHit(today.plusDays(7), cut(s, m));
        m = D_AFTER_TOMORROW.matcher(s);
        if (m.find()) return new DateHit(today.plusDays(2), cut(s, m));
        m = D_TOMORROW.matcher(s);
        if (m.find()) return new DateHit(today.plusDays(1), cut(s, m));
        m = D_TODAY.matcher(s);
        if (m.find()) return new DateHit(today, cut(s, m));
        m = D_WEEKDAY.matcher(s);
        if (m.find()) {
            DayOfWeek target = WEEKDAYS.get(stripAccents(m.group("w")));
            int delta = (target.getValue() - today.getDayOfWeek().getValue() + 7) % 7;
            if (delta == 0) delta = 7;
            return new DateHit(today.plusDays(delta), cut(s, m));
        }
        m = D_DAY.matcher(s);
        if (m.find()) {
            int day = Integer.parseInt(m.group("d"));
            LocalDate base = day >= today.getDayOfMonth() ? today : today.plusMonths(1).withDayOfMonth(1);
            try {
                return new DateHit(base.withDayOfMonth(day), cut(s, m));
            } catch (DateTimeException e) {
                return null;
            }
        }
        return null;
    }

    static String buildTitle(String s) {
        String t = IN_AGENDA.matcher(" " + s + " ").replaceAll(" ");
        t = t.replaceAll("\\s+", " ").replaceAll("^[\\s,]+|[\\s,]+$", "");
        String prev;
        do {
            prev = t;
            t = LEAD.matcher(t).replaceFirst("").replaceAll("^[\\s,]+", "");
            t = TRAIL.matcher(t).replaceFirst("").replaceAll("[\\s,]+$", "");
        } while (!t.equals(prev));
        return t.isEmpty() ? "Evento" : capitalize(t);
    }

    private static String capitalize(String s) {
        if (s.isEmpty()) return s;
        return s.substring(0, 1).toUpperCase(Locale.forLanguageTag("es-ES")) + s.substring(1);
    }
}
