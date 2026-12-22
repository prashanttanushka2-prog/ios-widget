package com.prashant.motu;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Shrinks a calendar feed to repeating events and events from the last month on; drops guests, notes and attachments. */
public class IcsTrim {
    private static final Pattern START = Pattern.compile("DTSTART[^:]*:(\\d{8})"), END = Pattern.compile("DTEND[^:]*:(\\d{8})");
    public static String trim(Reader r, long now) throws IOException {
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US);
        String from = f.format(new java.util.Date(now - 35L * 86400000L));
        BufferedReader br = new BufferedReader(r);
        StringBuilder out = new StringBuilder("BEGIN:VCALENDAR\n"), ev = null; String line, prev = null; int depth = 0;
        while (true) {
            line = br.readLine();
            if (line != null && line.length() > 0 && (line.charAt(0) == ' ' || line.charAt(0) == '\t')) { if (prev != null && prev.length() < 20000) { prev += line.substring(1); } continue; }
            String l = prev; prev = line;
            if (l != null) {
                if (l.equals("BEGIN:VEVENT")) { ev = new StringBuilder(); depth = 0; }
                else if (l.equals("END:VEVENT") && ev != null) {
                    String b = ev.toString(); Matcher m = END.matcher(b); boolean has = m.find(); if (!has) { m = START.matcher(b); has = m.find(); }
                    if (b.contains("\nRRULE") || b.contains("\nRECURRENCE-ID") || (has && m.group(1).compareTo(from) >= 0)) { out.append("BEGIN:VEVENT").append(b).append("\nEND:VEVENT\n"); }
                    ev = null; if (out.length() > 2500000) { break; }
                }
                else if (ev != null) {
                    if (l.startsWith("BEGIN:")) { depth++; } else if (l.startsWith("END:")) { depth--; }
                    else if (depth == 0 && l.matches("(?s)(?:SUMMARY|DTSTART|DTEND|DURATION|RRULE|EXDATE|RECURRENCE-ID|UID|STATUS|LOCATION)[;:].*")) { ev.append("\n").append(l); }
                }
                else if (l.startsWith("X-WR-CALNAME")) { out.append(l).append("\n"); }
            }
            if (line == null) { break; }
        }
        return out.append("END:VCALENDAR\n").toString();
    }
}
