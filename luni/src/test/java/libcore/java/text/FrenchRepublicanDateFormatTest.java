/*
 * Copyright (C) 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package libcore.java.text;

import java.text.DateFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.SimpleTimeZone;
import java.util.TimeZone;

import junit.framework.TestCase;

public class FrenchRepublicanDateFormatTest extends TestCase {
    private static final Locale REPUBLICAN = Locale.forLanguageTag("fr-FR-u-ca-frrev");

    public void testStylesAndLocalDateRange() throws Exception {
        for (String id : new String[] {"UTC", "Europe/Paris", "America/New_York"}) {
            for (Locale locale : new Locale[] {REPUBLICAN, Locale.forLanguageTag("en-US-u-ca-frrev")}) {
                for (int style : new int[] {DateFormat.FULL, DateFormat.LONG,
                        DateFormat.MEDIUM, DateFormat.SHORT}) {
                    DateFormat format = DateFormat.getDateInstance(style, locale);
                    format.setTimeZone(TimeZone.getTimeZone(id));
                    format.setLenient(false);
                    android.icu.text.DateFormat icu =
                            android.icu.text.DateFormat.getDateInstance(style, locale);
                    icu.setTimeZone(android.icu.util.TimeZone.getTimeZone(id));
                    for (String day : new String[] {"1792-09-22", "1795-09-22", "2026-09-22",
                            "2026-09-23", "2026-12-02", "2101-09-22"}) {
                        Date date = Date.from(LocalDate.parse(day).atStartOfDay(ZoneId.of(id)).toInstant());
                        String text = format.format(date);
                        assertEquals(icu.format(date), text);
                        assertEquals(date, format.parse(text));
                    }
                }
            }
        }
    }

    public void testRecoveryAndCivilPaths() throws Exception {
        Date middle = Date.from(Instant.parse("2026-12-02T00:00:00Z"));
        DateFormat format = DateFormat.getDateInstance(DateFormat.LONG, REPUBLICAN);
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        format.setLenient(false);
        for (String day : new String[] {"0001-01-01", "1792-09-21", "2101-09-23", "9999-12-31"}) {
            Date outside = Date.from(Instant.parse(day + "T00:00:00Z"));
            try {
                format.format(outside);
                fail("Date outside the ephemeris: " + day);
            } catch (IllegalArgumentException expected) {
            }
            assertEquals(middle, format.parse("11 frimaire an 235"));
            assertEquals("11 frimaire an 235", format.format(middle));
            DateFormat.getTimeInstance(DateFormat.SHORT, REPUBLICAN).format(outside);
            DateFormat.getDateInstance(DateFormat.LONG, Locale.FRANCE).format(outside);
            new SimpleDateFormat("yyyy-MM-dd", REPUBLICAN).format(outside);
        }
        try {
            format.parse("6 sans-culottide an 2");
            fail("A common year has five complementary days");
        } catch (ParseException expected) {
        }
        assertEquals(middle, format.parse("11 frimaire an 235"));
    }

    public void testParseAfterTimeZoneChangeAtRangeStart() throws Exception {
        DateFormat format = DateFormat.getDateInstance(DateFormat.LONG, REPUBLICAN);
        format.setLenient(false);
        Date epoch = Date.from(Instant.parse("1792-09-22T00:00:00Z"));
        Date modern = Date.from(Instant.parse("2026-12-02T01:00:00Z"));

        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        assertEquals("1 vendémiaire an 1", format.format(epoch));
        format.setTimeZone(TimeZone.getTimeZone("GMT-01:00"));
        assertEquals(modern, format.parse("11 frimaire an 235"));

        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        assertEquals("1 vendémiaire an 1", format.format(epoch));
        format.setTimeZone(TimeZone.getTimeZone("GMT-01:00"));
        try {
            format.parse("6 sans-culottide an 2");
            fail("A common year has five complementary days");
        } catch (ParseException expected) {
        }
        assertEquals(modern, format.parse("11 frimaire an 235"));
    }

    public void testCustomZone() throws Exception {
        SimpleDateFormat format = (SimpleDateFormat) DateFormat.getDateTimeInstance(
                DateFormat.LONG, DateFormat.SHORT, REPUBLICAN);
        format.applyPattern("d MMMM y G HH:mm");
        format.setTimeZone(new SimpleTimeZone(20 * 60 * 1000, "Custom"));
        Date date = Date.from(Instant.parse("2026-12-02T23:50:00Z"));
        assertEquals("12 frimaire 235 an 00:10", format.format(date));
        assertEquals(date, format.parse("12 frimaire 235 an 00:10"));
    }

    public void testBuilderWithUnsupportedLocaleCalendar() {
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(REPUBLICAN);
            Calendar civil = new Calendar.Builder().setTimeZone(TimeZone.getTimeZone("UTC"))
                    .setDate(2020, Calendar.JANUARY, 1).build();
            assertEquals("gregory", civil.getCalendarType());
            assertEquals(1577836800000L, civil.getTimeInMillis());

            Calendar iso = new Calendar.Builder().setLocale(Locale.forLanguageTag("fr-u-ca-iso8601"))
                    .setDate(2020, Calendar.JANUARY, 1).build();
            assertEquals(Calendar.MONDAY, iso.getFirstDayOfWeek());
            assertEquals(4, iso.getMinimalDaysInFirstWeek());
            try {
                new Calendar.Builder().setCalendarType("frrev");
                fail("Explicit requests for unsupported calendars must fail");
            } catch (IllegalArgumentException expected) {
            }
        } finally {
            Locale.setDefault(previous);
        }
    }
}
