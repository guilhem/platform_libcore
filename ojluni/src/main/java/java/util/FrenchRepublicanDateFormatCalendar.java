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

package java.util;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import sun.util.locale.provider.CalendarDataUtility;

/**
 * Adapts the ICU French Republican calendar to the fields used by java.text.DateFormat.
 * Its ephemeris covers local dates from September 22, 1792 to September 22, 2101 inclusive.
 * ICU rejects instants outside that range before this calendar publishes their fields.
 *
 * @hide
 */
public final class FrenchRepublicanDateFormatCalendar extends Calendar {
    private static final long serialVersionUID = 1L;
    private static final int NAME_FIELDS = ERA_MASK | MONTH_MASK | DAY_OF_WEEK_MASK | AM_PM_MASK;

    private final Locale locale;
    private transient android.icu.util.Calendar icu;
    private transient TimeZone namedZone;

    public FrenchRepublicanDateFormatCalendar(TimeZone zone, Locale locale) {
        super(zone, locale);
        this.locale = locale;
        // DateFormat clears or sets the calendar before use. The Unix epoch is
        // inside the ephemeris independently of the device's current date.
        setTimeInMillis(0);
    }

    private android.icu.util.Calendar delegate() {
        TimeZone zone = getTimeZone();
        // Keep ICU's historical and future rules for unmodified system zones.
        // DateFormat clients can also supply and mutate their own TimeZone.
        if (icu == null || (namedZone != null && !namedZone.equals(zone))) {
            TimeZone candidate = TimeZone.getTimeZone(zone.getID());
            namedZone = zone.equals(candidate) ? candidate : null;
            android.icu.util.TimeZone icuZone = namedZone == null
                    ? new FormatZone(zone) : android.icu.util.TimeZone.getTimeZone(zone.getID());
            icu = android.icu.util.Calendar.getInstance(icuZone, locale);
        }
        icu.setLenient(isLenient());
        icu.setFirstDayOfWeek(getFirstDayOfWeek());
        icu.setMinimalDaysInFirstWeek(getMinimalDaysInFirstWeek());
        return icu;
    }

    @Override
    public String getCalendarType() {
        return "frrev";
    }

    @Override
    public void setTimeZone(TimeZone zone) {
        super.setTimeZone(zone);
        icu = null;
    }

    @Override
    public Object clone() {
        FrenchRepublicanDateFormatCalendar copy = (FrenchRepublicanDateFormatCalendar) super.clone();
        copy.icu = null;
        return copy;
    }

    @Override
    protected void computeFields() {
        setTimeInMillis(time);
    }

    @Override
    public void setTimeInMillis(long millis) {
        android.icu.util.Calendar cal = delegate();
        cal.setTimeInMillis(millis);
        for (int field = 0; field < FIELD_COUNT; field++) {
            internalSet(field, cal.get(field));
        }
        // Resolving the first ICU field rejects an out-of-range instant. Commit it
        // only after successful conversion so callers can reuse the same formatter.
        time = millis;
        isTimeSet = true;
        setFieldsComputed(ALL_FIELDS);
    }

    @Override
    protected void computeTime() {
        android.icu.util.Calendar cal = delegate();
        cal.clear();
        // Both calendar APIs use the same field numbers up to FIELD_COUNT.
        // Let java.util.Calendar choose the user's most recently set combination.
        int selected = selectFields();
        for (int field = 0; field < FIELD_COUNT; field++) {
            if (isFieldSet(selected, field) && isSet(field)) {
                cal.set(field, internalGet(field));
            }
        }
        long millis = cal.getTimeInMillis();
        if (!isLenient()) {
            for (int field = 0; field < FIELD_COUNT; field++) {
                if (isExternallySet(field) && internalGet(field) != cal.get(field)) {
                    throw new IllegalArgumentException("Invalid calendar field " + field);
                }
            }
        }
        // Normalize lenient values before the next call to Calendar.set().
        int normalized = selected | getSetStateFields();
        for (int field = 0; field < FIELD_COUNT; field++) {
            if (isFieldSet(normalized, field)) {
                internalSet(field, cal.get(field));
            }
        }
        time = millis;
        setFieldsNormalized(normalized);
    }

    private android.icu.util.Calendar atCurrentTime() {
        long millis = getTimeInMillis();
        android.icu.util.Calendar cal = delegate();
        cal.setTimeInMillis(millis);
        return cal;
    }

    @Override
    public void add(int field, int amount) {
        android.icu.util.Calendar cal = atCurrentTime();
        cal.add(field, amount);
        setTimeInMillis(cal.getTimeInMillis());
    }

    @Override
    public void roll(int field, boolean up) {
        roll(field, up ? 1 : -1);
    }

    @Override
    public void roll(int field, int amount) {
        android.icu.util.Calendar cal = atCurrentTime();
        cal.roll(field, amount);
        setTimeInMillis(cal.getTimeInMillis());
    }

    @Override
    public int getMinimum(int field) {
        return delegate().getMinimum(field);
    }
    @Override
    public int getMaximum(int field) {
        return delegate().getMaximum(field);
    }
    @Override
    public int getGreatestMinimum(int field) {
        return delegate().getGreatestMinimum(field);
    }
    @Override
    public int getLeastMaximum(int field) {
        return delegate().getLeastMaximum(field);
    }
    @Override
    public int getActualMinimum(int field) {
        return atCurrentTime().getActualMinimum(field);
    }
    @Override
    public int getActualMaximum(int field) {
        return atCurrentTime().getActualMaximum(field);
    }

    @Override
    public String getDisplayName(int field, int style, Locale loc) {
        if (style == ALL_STYLES) {
            style = SHORT;
        }
        if (!checkDisplayNameParams(field, style, SHORT, NARROW_FORMAT, loc, NAME_FIELDS)) {
            return null;
        }
        return CalendarDataUtility.retrieveFieldValueName(getCalendarType(), field, get(field), style, loc);
    }

    @Override
    public Map<String, Integer> getDisplayNames(int field, int style, Locale loc) {
        if (!checkDisplayNameParams(field, style, ALL_STYLES, NARROW_FORMAT, loc, NAME_FIELDS)) {
            return null;
        }
        complete();
        return CalendarDataUtility.retrieveFieldValueNames(getCalendarType(), field, style, loc);
    }

    // DateFormat accepts arbitrary Java TimeZones, including user-defined rules and IDs.
    private static final class FormatZone extends android.icu.util.TimeZone {
        private static final long serialVersionUID = 1L;
        private final TimeZone zone;

        FormatZone(TimeZone zone) {
            this.zone = zone;
            setID(zone.getID());
        }

        @Override
        public int getOffset(int era, int year, int month, int day, int weekday, int millis) {
            return zone.getOffset(era, year, month, day, weekday, millis);
        }

        @Override
        public void getOffset(long millis, boolean local, int[] offsets) {
            if (local) {
                // GregorianCalendar resolves gaps and overlaps using the supplied Java rules.
                GregorianCalendar wall = new GregorianCalendar(zone, Locale.ROOT);
                // Move from nominal wall-clock milliseconds to an instant in this zone.
                LocalDateTime utc = LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneOffset.UTC);
                wall.clear();
                wall.set(utc.getYear(), utc.getMonthValue() - 1, utc.getDayOfMonth(),
                        utc.getHour(), utc.getMinute(), utc.getSecond());
                wall.set(MILLISECOND, utc.getNano() / 1000000);
                offsets[0] = wall.get(ZONE_OFFSET);
                offsets[1] = wall.get(DST_OFFSET);
            } else {
                offsets[0] = zone.getRawOffset();
                offsets[1] = zone.getOffset(millis) - offsets[0];
            }
        }

        @Override
        public int getRawOffset() {
            return zone.getRawOffset();
        }
        @Override
        public void setRawOffset(int offset) {
            zone.setRawOffset(offset);
        }
        @Override
        public boolean useDaylightTime() {
            return zone.useDaylightTime();
        }
        @Override
        public boolean inDaylightTime(Date date) {
            return zone.inDaylightTime(date);
        }
    }
}
