#!/usr/bin/env python3
"""
Writes the table of parser test cases to extraction/src/test/resources/margin/cases.tsv.

Each expected value comes from Python date math here, not from the Kotlin parser.
Columns: lang, reference time, day order (DMY or MDY), text, expected.
Expected is "none", or "match|start|end|granularity". Use "*" in match to skip the span check,
and "-" in end for no end. Two or more expected candidates are joined with " ;; ".
"""
from datetime import date, datetime, timedelta
import calendar
import os

ROWS = []

def R(s):
    return datetime.fromisoformat(s)

R1 = R("2027-03-10T09:00")   # Wednesday
R2 = R("2027-12-30T10:00")   # Thursday, near the end of the year
R3 = R("2028-02-27T10:00")   # Sunday, leap year
R4 = R("2027-03-27T12:00")   # Saturday, the night before summer time starts in Europe
R5 = R("2027-10-30T12:00")   # Saturday, the night before summer time ends in Europe
R6 = R("2027-01-31T09:00")   # Sunday, end of a long month
R7 = R("2027-06-14T08:00")   # Monday
R8 = R("2027-09-03T18:00")   # Friday

assert R1.weekday() == 2 and R2.weekday() == 3 and R3.weekday() == 6 and R4.weekday() == 5
assert R5.weekday() == 5 and R6.weekday() == 6 and R7.weekday() == 0 and R8.weekday() == 4

def day(d): return d.strftime("%Y-%m-%d")
def at(d, h, m=0): return d.strftime("%Y-%m-%d") + "T%02d:%02d" % (h, m)
def plus(ref, n): return (ref.date() + timedelta(days=n))
def monday(ref): return ref.date() - timedelta(days=ref.weekday())
def upcoming(ref, wd):  # wd: 0 = Monday. Today counts.
    return ref.date() + timedelta(days=(wd - ref.weekday()) % 7)
def next_week(ref, wd): return monday(ref) + timedelta(days=7 + wd)
def previous(ref, wd):
    delta = (ref.weekday() - wd) % 7
    return ref.date() - timedelta(days=delta or 7)
def end_of_month(ref): return date(ref.year, ref.month, calendar.monthrange(ref.year, ref.month)[1])
def add_months(d, n):
    m = d.month - 1 + n
    y = d.year + m // 12
    m = m % 12 + 1
    return date(y, m, min(d.day, calendar.monthrange(y, m)[1]))
def infer(ref, mo, d):
    t = date(ref.year, mo, d)
    return date(ref.year + 1, mo, d) if (ref.date() - t).days > 60 else t
def eod(d): return d.strftime("%Y-%m-%d") + "T23:59"

def case(lang, ref, text, expected, order="DMY"):
    ROWS.append("\t".join([lang, ref.isoformat(timespec="minutes"), order, text, expected]))

def E(match, start, gran, end="-"):
    return "|".join([match, start, end, gran])

WD_EN = ["Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"]
WD_SQ_ACC = ["të hënën", "të martën", "të mërkurën", "të enjten", "të premten", "të shtunën", "të dielën"]
WD_SQ_NOM = ["e hënë", "e martë", "e mërkurë", "e enjte", "e premte", "e shtunë", "e diel"]
MO_EN = ["January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December"]
MO_SQ = ["janar", "shkurt", "mars", "prill", "maj", "qershor", "korrik", "gusht", "shtator", "tetor", "nëntor", "dhjetor"]

# ---------------- English: relative days ----------------
for ref in (R1, R2, R6):
    case("en", ref, "Dentist today", E("today", day(plus(ref, 0)), "DAY"))
    case("en", ref, "Call mom tomorrow", E("tomorrow", day(plus(ref, 1)), "DAY"))
    case("en", ref, "We met yesterday", E("yesterday", day(plus(ref, -1)), "DAY"))
    case("en", ref, "Pick up the parcel the day after tomorrow", E("the day after tomorrow", day(plus(ref, 2)), "DAY"))
    case("en", ref, "Party tonight", E("tonight", at(plus(ref, 0), 19), "TIME"))
case("en", R1, "Lunch tmrw", E("tmrw", day(plus(R1, 1)), "DAY"))
case("en", R1, "It rained the day before yesterday", E("the day before yesterday", day(plus(R1, -2)), "DAY"))
case("en", R1, "TOMORROW: submit form", E("TOMORROW", day(plus(R1, 1)), "DAY"))

# ---------------- English: weekdays ----------------
for ref in (R1, R7, R8):
    for wd in range(7):
        case("en", ref, "Meet Sam next %s" % WD_EN[wd], E("next " + WD_EN[wd], day(next_week(ref, wd)), "DAY"))
    for wd in (0, 2, 4, 6):
        case("en", ref, "Gym on %s" % WD_EN[wd], E("on " + WD_EN[wd], day(upcoming(ref, wd)), "DAY"))
        case("en", ref, "It was last %s" % WD_EN[wd], E("last " + WD_EN[wd], day(previous(ref, wd)), "DAY"))
        case("en", ref, "Review this %s" % WD_EN[wd], E("this " + WD_EN[wd], day(upcoming(ref, wd)), "DAY"))
case("en", R1, "Report due Fri", E("due Fri", day(upcoming(R1, 4)), "DAY"))
case("en", R1, "Send it by Fri.", E("by Fri.", day(upcoming(R1, 4)), "DAY"))
case("en", R1, "Call back on Tue", E("on Tue", day(upcoming(R1, 1)), "DAY"))
case("en", R1, "Thursday works", E("Thursday", day(upcoming(R1, 3)), "DAY"))
case("en", R1, "Friday next week", E("Friday next week", day(next_week(R1, 4)), "DAY"))
case("en", R1, "this coming Saturday", E("this coming Saturday", day(upcoming(R1, 5)), "DAY"))

# ---------------- English: offsets ----------------
for ref in (R1, R2):
    case("en", ref, "Follow up in 3 days", E("in 3 days", day(plus(ref, 3)), "DAY"))
    case("en", ref, "Check again in 2 weeks", E("in 2 weeks", day(plus(ref, 14)), "DAY"))
    case("en", ref, "Renew in 6 months", E("in 6 months", day(add_months(ref.date(), 6)), "DAY"))
    case("en", ref, "Retest in a week", E("in a week", day(plus(ref, 7)), "DAY"))
    case("en", ref, "Call in two days", E("in two days", day(plus(ref, 2)), "DAY"))
    case("en", ref, "Ship 10 days from now", E("10 days from now", day(plus(ref, 10)), "DAY"))
    case("en", ref, "That was 3 days ago", E("3 days ago", day(plus(ref, -3)), "DAY"))
case("en", R1, "Repair a week from today", E("a week from today", day(plus(R1, 7)), "DAY"))
case("en", R1, "Pay within 30 days", E("within 30 days", day(plus(R1, 30)), "DAY"))
case("en", R1, "Return in a year", E("in a year", "2028-03-10", "DAY"))
case("en", R6, "Invoice in 1 month", E("in 1 month", "2027-02-28", "DAY"))

# ---------------- English: units and periods ----------------
for ref in (R1, R2, R8):
    m = monday(ref)
    case("en", ref, "Plan next week", E("next week", day(m + timedelta(days=7)), "WEEK", eod(m + timedelta(days=13))))
    case("en", ref, "Busy this week", E("this week", day(m), "WEEK", eod(m + timedelta(days=6))))
    first_next = add_months(date(ref.year, ref.month, 1), 1)
    case("en", ref, "Taxes next month", E("next month", day(first_next), "MONTH", eod(date(first_next.year, first_next.month, calendar.monthrange(first_next.year, first_next.month)[1]))))
case("en", R1, "Budget last month", E("last month", "2027-02-01", "MONTH", "2027-02-28T23:59"))
case("en", R1, "Trip next year", E("next year", "2028-01-01", "MONTH", "2028-12-31T23:59"))
case("en", R1, "Finish by the end of the month", E("by the end of the month", day(end_of_month(R1)), "DAY"))
case("en", R1, "Draft by end of week", E("by end of week", day(monday(R1) + timedelta(days=4)), "DAY"))
case("en", R8, "Wrap up end of the week", E("end of the week", day(monday(R8) + timedelta(days=4)), "DAY"))
case("en", R4, "Clean end of week", E("end of week", day(monday(R4) + timedelta(days=6)), "DAY"))
case("en", R2, "Close books end of the year", E("end of the year", "2027-12-31", "DAY"))
case("en", R1, "Hike this weekend", E("this weekend", day(upcoming(R1, 5)), "RANGE", eod(upcoming(R1, 6))))
case("en", R1, "Visit next weekend", E("next weekend", day(next_week(R1, 5)), "RANGE", eod(next_week(R1, 6))))
case("en", R4, "Read on the weekend", E("on the weekend", day(R4.date()), "RANGE", eod(R4.date() + timedelta(days=1))))
case("en", R1, "We hiked last weekend", E("last weekend", day(monday(R1) - timedelta(days=2)), "RANGE", eod(monday(R1) - timedelta(days=1))))

# ---------------- English: shorthand ----------------
case("en", R1, "Need this eod", E("eod", at(R1.date(), 17), "TIME"))
case("en", R1, "Send figures by EOD", E("by EOD", at(R1.date(), 17), "TIME"))
case("en", R1, "Status report eow", E("eow", at(upcoming(R1, 4), 17), "TIME"))
case("en", R4, "Status report eow", E("eow", at(next_week(R4, 4), 17), "TIME"))
case("en", R1, "Close out eom", E("eom", day(end_of_month(R1)), "DAY"))
case("en", R1, "Reply by end of day", E("by end of day", at(R1.date(), 17), "TIME"))
case("en", R1, "Workshop w/c 15th", E("w/c 15th", "2027-03-15", "WEEK", "2027-03-21T23:59"))
case("en", R1, "Holiday week commencing 5 April", E("week commencing 5 April", "2027-04-05", "WEEK", "2027-04-11T23:59"))
case("en", R1, "Invoice due 12/3", E("due 12/3", "2027-03-12", "DAY"))
case("en", R1, "Invoice due 12/3", E("due 12/3", "2027-12-03", "DAY"), order="MDY")

# ---------------- English: absolute dates ----------------
for ref in (R1, R2, R7):
    for mo in (1, 3, 5, 8, 12):
        d = 12 if mo != 2 else 10
        exp = infer(ref, mo, d)
        case("en", ref, "Concert on %s %d" % (MO_EN[mo - 1], d), E("on %s %d" % (MO_EN[mo - 1], d), day(exp), "DAY"))
        case("en", ref, "Concert %d %s" % (d, MO_EN[mo - 1]), E("%d %s" % (d, MO_EN[mo - 1]), day(exp), "DAY"))
case("en", R1, "Due March 12th", E("Due March 12th", "2027-03-12", "DAY"))
case("en", R1, "Kickoff on the 12th of April", E("on the 12th of April", "2027-04-12", "DAY"))
case("en", R1, "Deadline Mar 15, 2028", E("Mar 15, 2028", "2028-03-15", "DAY"))
case("en", R1, "Opening 21 Sept 2027", E("21 Sept 2027", "2027-09-21", "DAY"))
case("en", R1, "Flight 2027-04-02", E("2027-04-02", "2027-04-02", "DAY"))
case("en", R1, "Flight 12.03.2027", E("12.03.2027", "2027-03-12", "DAY"))
case("en", R1, "Flight 12.03.2027", E("12.03.2027", "2027-03-12", "DAY"), order="MDY")
case("en", R1, "Notes 03/04/2027", E("03/04/2027", "2027-04-03", "DAY"))
case("en", R1, "Notes 03/04/2027", E("03/04/2027", "2027-03-04", "DAY"), order="MDY")
case("en", R1, "Notes 25/04/2027", E("25/04/2027", "2027-04-25", "DAY"), order="MDY")
case("en", R1, "Notes 04/25/27", E("04/25/27", "2027-04-25", "DAY"))
case("en", R1, "Dinner 20/03", E("20/03", "2027-03-20", "DAY"))
case("en", R1, "Rent the 1st", E("the 1st", "2027-04-01", "DAY"))
case("en", R1, "Call on the 15th", E("on the 15th", "2027-03-15", "DAY"))
case("en", R1, "Pay the 10th", E("the 10th", "2027-03-10", "DAY"))
case("en", R6, "Report on the 30th", E("on the 30th", "2027-03-30", "DAY"))
case("en", R2, "Party on 2 January", E("on 2 January", "2028-01-02", "DAY"))
case("en", R2, "Recap 20 December", E("20 December", "2027-12-20", "DAY"))
case("en", R2, "Check 05/01", E("05/01", "2028-01-05", "DAY"))
case("en", R1, "Plan for April 2027", E("April 2027", "2027-04-01", "MONTH", "2027-04-30T23:59"))
case("en", R1, "Vacation in August", E("in August", "2027-08-01", "MONTH", "2027-08-31T23:59"))
case("en", R1, "Report in January", E("in January", "2028-01-01", "MONTH", "2028-01-31T23:59"))

# ---------------- Leap years ----------------
case("en", R3, "Birthday on February 29", E("on February 29", "2028-02-29", "DAY"))
case("en", R1, "Leap day February 29", E("February 29", "2028-02-29", "DAY"))
case("en", R3, "Call in 2 days", E("in 2 days", "2028-02-29", "DAY"))
case("en", R3, "Plan tomorrow", E("tomorrow", "2028-02-28", "DAY"))
case("en", R3, "Pay the 29th", E("the 29th", "2028-02-29", "DAY"))
case("en", R3, "Due 29.02.2028", E("Due 29.02.2028", "2028-02-29", "DAY"))
case("en", R1, "Bad date 29.02.2027", "none")
case("en", R1, "Bad date 31/04", "none")
case("en", R3, "Report end of the month", E("end of the month", "2028-02-29", "DAY"))

# ---------------- English: times ----------------
case("en", R1, "Meet at 3pm", E("at 3pm", at(R1.date(), 15), "TIME"))
case("en", R1, "Standup 9:30", E("9:30", at(R1.date(), 9, 30), "TIME"))
case("en", R1, "Call at 3", E("at 3", at(R1.date(), 15), "TIME"))
case("en", R1, "Call at 9", E("at 9", at(R1.date(), 9), "TIME"))
case("en", R1, "Call at 12", E("at 12", at(R1.date(), 12), "TIME"))
case("en", R1, "Train 15:00", E("15:00", at(R1.date(), 15), "TIME"))
case("en", R1, "Bus at 7:45 am", E("at 7:45 am", at(R1.date(), 7, 45), "TIME"))
case("en", R1, "Bus at 7:45 p.m.", E("at 7:45 p.m.", at(R1.date(), 19, 45), "TIME"))
case("en", R1, "Lunch at noon", E("at noon", at(R1.date(), 12), "TIME"))
case("en", R1, "Deploy at midnight", E("at midnight", at(R1.date(), 23, 59), "TIME"))
case("en", R1, "Yoga 11am", E("11am", at(R1.date(), 11), "TIME"))
case("en", R1, "Yoga 12am", E("12am", at(R1.date(), 0), "TIME"))
case("en", R1, "Yoga 12pm", E("12pm", at(R1.date(), 12), "TIME"))
case("en", R1, "Talk 18h30", E("18h30", at(R1.date(), 18, 30), "TIME"))
case("en", R1, "Call around 4", E("around 4", at(R1.date(), 16), "TIME"))
case("en", R1, "Walk this morning", E("this morning", at(R1.date(), 9), "TIME"))
case("en", R1, "Nap this afternoon", E("this afternoon", at(R1.date(), 15), "TIME"))
case("en", R1, "Movie this evening", E("this evening", at(R1.date(), 19), "TIME"))
case("en", R1, "Run tomorrow morning", E("tomorrow morning", at(plus(R1, 1), 9), "TIME"))
case("en", R1, "Call Friday afternoon", E("Friday afternoon", at(upcoming(R1, 4), 15), "TIME"))
case("en", R1, "Dinner tomorrow at 8 in the evening", E("tomorrow at 8 in the evening", at(plus(R1, 1), 20), "TIME"))
case("en", R1, "Call at 8 in the evening", E("at 8 in the evening", at(R1.date(), 20), "TIME"))
case("en", R1, "Meet tomorrow at 10", E("tomorrow at 10", at(plus(R1, 1), 10), "TIME"))
case("en", R1, "Meet tomorrow at 10:15pm", E("tomorrow at 10:15pm", at(plus(R1, 1), 22, 15), "TIME"))
case("en", R1, "Call the dentist next Friday at 3pm", E("next Friday at 3pm", at(next_week(R1, 4), 15), "TIME"))
case("en", R1, "At 5pm on Monday team sync", E("At 5pm on Monday", at(upcoming(R1, 0), 17), "TIME"))
case("en", R1, "3pm tomorrow call", E("3pm tomorrow", at(plus(R1, 1), 15), "TIME"))
case("en", R1, "Review on March 12 at 14:00", E("on March 12 at 14:00", at(date(2027, 3, 12), 14), "TIME"))
case("en", R1, "Review 12/03 at 9am", E("12/03 at 9am", at(date(2027, 3, 12), 9), "TIME"))
case("en", R1, "Coffee tomorrow at noon", E("tomorrow at noon", at(plus(R1, 1), 12), "TIME"))
case("en", R1, "Monday 9:00 kickoff", E("Monday 9:00", at(upcoming(R1, 0), 9), "TIME"))

# ---------------- English: ranges ----------------
case("en", R1, "Workshop 3-5pm", E("3-5pm", at(R1.date(), 15), "RANGE", at(R1.date(), 17)))
case("en", R1, "Workshop 3–5pm tomorrow", E("3–5pm tomorrow", at(plus(R1, 1), 15), "RANGE", at(plus(R1, 1), 17)))
case("en", R1, "Clinic 10:30-12:00", E("10:30-12:00", at(R1.date(), 10, 30), "RANGE", at(R1.date(), 12)))
case("en", R1, "Shift 11-1pm", E("11-1pm", at(R1.date(), 11), "RANGE", at(R1.date(), 13)))
case("en", R1, "Monday 9am-11am planning", E("Monday 9am-11am", at(upcoming(R1, 0), 9), "RANGE", at(upcoming(R1, 0), 11)))
case("en", R1, "Off from Monday to Wednesday", E("from Monday to Wednesday", day(upcoming(R1, 0)), "RANGE", eod(upcoming(R1, 0) + timedelta(days=2))))
case("en", R1, "Trip from 12 April to 15 April", E("from 12 April to 15 April", "2027-04-12", "RANGE", "2027-04-15T23:59"))
case("en", R1, "Expo 3 May - 5 May", E("3 May - 5 May", "2027-05-03", "RANGE", "2027-05-05T23:59"))
case("en", R1, "Call between 2pm and 4pm", E("between 2pm and 4pm", at(R1.date(), 14), "RANGE", at(R1.date(), 16)))
case("en", R1, "Meet from 3 to 5pm", E("from 3 to 5pm", at(R1.date(), 15), "RANGE", at(R1.date(), 17)))
case("en", R1, "Course Monday until Friday", E("Monday until Friday", day(upcoming(R1, 0)), "RANGE", eod(upcoming(R1, 0) + timedelta(days=4))))

# ---------------- English: several dates in one text ----------------
case("en", R1, "Draft tomorrow, final next Friday", E("tomorrow", day(plus(R1, 1)), "DAY") + " ;; " + E("next Friday", day(next_week(R1, 4)), "DAY"))
case("en", R1, "Send the report by the 12th. Meet Ana tomorrow at noon.", E("by the 12th", "2027-03-12", "DAY") + " ;; " + E("tomorrow at noon", at(plus(R1, 1), 12), "TIME"))

# ---------------- English: false positive traps ----------------
for t in [
    "She was born in 1999.", "The 1984 film is great.", "Version 2.3 is out", "Add 1/2 cup of sugar", "Score was 3-2",
    "Call 555-1234 now", "Room 12 on floor 3", "Price is 12.50 euros", "I may go", "The sun is bright",
    "He sat down", "Chapter 7", "The 21st century", "In 2027 we grow", "A ratio of 3:2", "We need 3 more",
    "My march to the sea", "Wed the couple", "Use 10 mg twice", "The 4th of the list", "1.5 liters",
    "ISBN 978-3-16-148410-0", "Mon Dieu", "Page 2 of 10", "Sprint 12", "The year 1990 was cold",
    "24/7 support", "Rated 4.5", "Track 05/12/xx", "Episode 10", "x = 3 - 5", "We were at 50%",
    "Mayday call", "Today's special is soup",
]:
    expected = "none"
    if t == "Today's special is soup":
        expected = E("Today", day(R1.date()), "DAY")
    case("en", R1, t, expected)

# ---------------- Albanian: relative days ----------------
for ref in (R1, R2, R6):
    case("sq", ref, "Dentisti sot", E("sot", day(plus(ref, 0)), "DAY"))
    case("sq", ref, "Telefono mamin nesër", E("nesër", day(plus(ref, 1)), "DAY"))
    case("sq", ref, "Pasnesër shkojmë në Durrës", E("Pasnesër", day(plus(ref, 2)), "DAY"))
    case("sq", ref, "U takuam dje", E("dje", day(plus(ref, -1)), "DAY"))
    case("sq", ref, "Festë sonte", E("sonte", at(plus(ref, 0), 19), "TIME"))
case("sq", R1, "Takim neser", E("neser", day(plus(R1, 1)), "DAY"))
case("sq", R1, "Ishte pardje", E("pardje", day(plus(R1, -2)), "DAY"))

# ---------------- Albanian: weekdays ----------------
for ref in (R1, R7, R8):
    for wd in range(7):
        case("sq", ref, "Takim %s" % WD_SQ_ACC[wd], E(WD_SQ_ACC[wd], day(upcoming(ref, wd)), "DAY"))
    for wd in (0, 2, 4, 6):
        case("sq", ref, "Mbledhje %s e ardhshme" % WD_SQ_ACC[wd], E(WD_SQ_ACC[wd] + " e ardhshme", day(next_week(ref, wd)), "DAY"))
        case("sq", ref, "Ishte %s e kaluar" % WD_SQ_ACC[wd], E(WD_SQ_ACC[wd] + " e kaluar", day(previous(ref, wd)), "DAY"))
        case("sq", ref, "Provim këtë %s" % WD_SQ_NOM[wd].split(" ")[1] if False else "Provim këtë " + WD_SQ_ACC[wd], E("këtë " + WD_SQ_ACC[wd], day(upcoming(ref, wd)), "DAY"))
case("sq", R1, "Afati: deri të premten", E("deri të premten", day(upcoming(R1, 4)), "DAY"))
case("sq", R1, "Dorëzo raportin para së premtes", E("së premtes", day(upcoming(R1, 4)), "DAY"))
case("sq", R1, "Palestër të hënën tjetër", E("të hënën tjetër", day(next_week(R1, 0)), "DAY"))
case("sq", R1, "Takim te henen", E("te henen", day(upcoming(R1, 0)), "DAY"))
case("sq", R1, "E premte është mirë", E("E premte", day(upcoming(R1, 4)), "DAY"))

# ---------------- Albanian: offsets and periods ----------------
for ref in (R1, R2):
    m = monday(ref)
    case("sq", ref, "Kontroll pas 3 ditësh", E("pas 3 ditësh", day(plus(ref, 3)), "DAY"))
    case("sq", ref, "Kthehu pas dy javësh", E("pas dy javësh", day(plus(ref, 14)), "DAY"))
    case("sq", ref, "Rinovo pas 6 muajsh", E("pas 6 muajsh", day(add_months(ref.date(), 6)), "DAY"))
    case("sq", ref, "Ndodhi para 3 ditësh", E("para 3 ditësh", day(plus(ref, -3)), "DAY"))
    case("sq", ref, "Plani javën tjetër", E("javën tjetër", day(m + timedelta(days=7)), "WEEK", eod(m + timedelta(days=13))))
    case("sq", ref, "Plani javën e ardhshme", E("javën e ardhshme", day(m + timedelta(days=7)), "WEEK", eod(m + timedelta(days=13))))
    case("sq", ref, "Shumë punë këtë javë", E("këtë javë", day(m), "WEEK", eod(m + timedelta(days=6))))
case("sq", R1, "Ishte javën e kaluar", E("javën e kaluar", day(monday(R1) - timedelta(days=7)), "WEEK", eod(monday(R1) - timedelta(days=1))))
case("sq", R1, "Taksat muajin tjetër", E("muajin tjetër", "2027-04-01", "MONTH", "2027-04-30T23:59"))
case("sq", R1, "Pushime vitin e ardhshëm", E("vitin e ardhshëm", "2028-01-01", "MONTH", "2028-12-31T23:59"))
case("sq", R1, "Paguaj brenda 30 ditëve", E("brenda 30 ditëve", day(plus(R1, 30)), "DAY"))
case("sq", R1, "Mbaroje në fund të muajit", E("në fund të muajit", day(end_of_month(R1)), "DAY"))
case("sq", R1, "Raporti fundi i javës", E("fundi i javës", day(monday(R1) + timedelta(days=4)), "DAY"))
case("sq", R1, "Ecje këtë fundjavë", E("këtë fundjavë", day(upcoming(R1, 5)), "RANGE", eod(upcoming(R1, 6))))
case("sq", R1, "Vizitë fundjavën e ardhshme", E("fundjavën e ardhshme", day(next_week(R1, 5)), "RANGE", eod(next_week(R1, 6))))
case("sq", R1, "Kemi dalë 2 ditë më parë", E("2 ditë më parë", day(plus(R1, -2)), "DAY"))
case("sq", R1, "Pas një jave", E("Pas një jave", day(plus(R1, 7)), "DAY"))

# ---------------- Albanian: absolute dates ----------------
for ref in (R1, R2, R7):
    for mo in (1, 3, 5, 8, 11, 12):
        exp = infer(ref, mo, 12)
        case("sq", ref, "Koncert më 12 %s" % MO_SQ[mo - 1], E("më 12 %s" % MO_SQ[mo - 1], day(exp), "DAY"))
case("sq", R1, "Dasma 5 maj 2028", E("5 maj 2028", "2028-05-05", "DAY"))
case("sq", R1, "Nisemi më 1 qershor", E("më 1 qershor", "2027-06-01", "DAY"))
case("sq", R1, "Afati 12/3", E("Afati 12/3", "2027-03-12", "DAY"))
case("sq", R1, "Takim më 20.03", E("më 20.03", "2027-03-20", "DAY"))
case("sq", R1, "Provimi 15.06.2027", E("15.06.2027", "2027-06-15", "DAY"))
case("sq", R1, "Paguaj më 15", E("më 15", "2027-03-15", "DAY"))
case("sq", R1, "Takim në datën 28", E("në datën 28", "2027-03-28", "DAY"))
case("sq", R1, "Udhëtim në gusht", E("në gusht", "2027-08-01", "MONTH", "2027-08-31T23:59"))
case("sq", R1, "Projekt për prill 2027", E("prill 2027", "2027-04-01", "MONTH", "2027-04-30T23:59"))
case("sq", R1, "Ditëlindja më 3 nentor", E("më 3 nentor", "2027-11-03", "DAY"))
case("sq", R1, "Raporti i 10 marsit", E("10 marsit", "2027-03-10", "DAY"))
case("sq", R2, "Festa më 2 janar", E("më 2 janar", "2028-01-02", "DAY"))

# ---------------- Albanian: times ----------------
case("sq", R1, "Takim në orën 3", E("në orën 3", at(R1.date(), 15), "TIME"))
case("sq", R1, "Takim në orën 10", E("në orën 10", at(R1.date(), 10), "TIME"))
case("sq", R1, "Treni ora 15:30", E("ora 15:30", at(R1.date(), 15, 30), "TIME"))
case("sq", R1, "Drekë në mesditë", E("në mesditë", at(R1.date(), 12), "TIME"))
case("sq", R1, "Takim me Anën nesër në orën 3", E("nesër në orën 3", at(plus(R1, 1), 15), "TIME"))
case("sq", R1, "Nesër në mëngjes vrapim", E("Nesër në mëngjes", at(plus(R1, 1), 9), "TIME"))
case("sq", R1, "Sot pasdite pushim", E("Sot pasdite", at(R1.date(), 15), "TIME"))
case("sq", R1, "Darkë të premten në mbrëmje", E("të premten në mbrëmje", at(upcoming(R1, 4), 19), "TIME"))
case("sq", R1, "Telefono në orën 8 të mbrëmjes", E("në orën 8 të mbrëmjes", at(R1.date(), 20), "TIME"))
case("sq", R1, "Takim të hënën në orën 9", E("të hënën në orën 9", at(upcoming(R1, 0), 9), "TIME"))
case("sq", R1, "Mbledhje rreth orës 4", E("rreth orës 4", at(R1.date(), 16), "TIME"))
case("sq", R1, "Takim më 12 mars në orën 14:00", E("më 12 mars në orën 14:00", at(date(2027, 3, 12), 14), "TIME"))
case("sq", R1, "Ecje këtë mëngjes", E("këtë mëngjes", at(R1.date(), 9), "TIME"))
case("sq", R1, "Seminar nga ora 3 deri në 5", E("nga ora 3 deri në 5", at(R1.date(), 15), "RANGE", at(R1.date(), 17)))
case("sq", R1, "Pushim nga e hëna deri të mërkurën", E("nga e hëna deri të mërkurën", day(upcoming(R1, 0)), "RANGE", eod(upcoming(R1, 0) + timedelta(days=2))))
case("sq", R1, "Klinika 10:30-12:00 nesër", E("10:30-12:00 nesër", at(plus(R1, 1), 10, 30), "RANGE", at(plus(R1, 1), 12)))

# ---------------- Albanian: traps ----------------
for t in [
    "Ai lindi në 1999.", "Filmi i vitit 1984", "Versioni 2.3", "Shto 1/2 lugë sheqer", "Rezultati 3-2", "Dhoma 12 kati 3",
    "Çmimi 12.50 lekë", "Kapitulli 7", "Faqe 2 nga 10", "Na duhen 3 të tjera", "Marsi është planet", "Shekulli 21",
]:
    case("sq", R1, t, "none")

# ---------------- A wrong language tag must not hide a date ----------------
case("en", R1, "Takim me Anën nesër në orën 3", E("nesër në orën 3", at(plus(R1, 1), 15), "TIME"))
case("sq", R1, "Takim, then lunch tomorrow at noon", E("tomorrow at noon", at(plus(R1, 1), 12), "TIME"))

# ---------------- Summer time (Europe/Tirane) ----------------
case("en", R4, "Call tomorrow at 2:30", E("tomorrow at 2:30", "2027-03-28T03:30", "TIME"))
case("en", R4, "Call tomorrow at 9", E("tomorrow at 9", "2027-03-28T09:00", "TIME"))
case("en", R5, "Call tomorrow at 2:30", E("tomorrow at 2:30", "2027-10-31T02:30", "TIME"))
case("en", R5, "Call in 2 days at 10", E("in 2 days at 10", "2027-11-01T10:00", "TIME"))
case("sq", R4, "Nesër në orën 2:30", E("Nesër në orën 2:30", "2027-03-28T03:30", "TIME"))

# A range that ends at noon, a 24-hour range, and a range past midnight (#3).
today = R1.date()
case("en", R1, "Workshop 9-12pm", E("9-12pm", at(today, 9), "RANGE", at(today, 12)))
case("en", R1, "Run 05:30-06:30", E("05:30-06:30", at(today, 5, 30), "RANGE", at(today, 6, 30)))
case("en", R1, "Party tomorrow 10pm-2am", E("tomorrow 10pm-2am", at(plus(R1, 1), 22), "RANGE", at(plus(R1, 2), 2)))
case("en", R1, "Shift 22:00-02:00", E("22:00-02:00", at(today, 22), "RANGE", at(plus(R1, 1), 2)))
case("en", R1, "Party from 10pm to 2am", E("from 10pm to 2am", at(today, 22), "RANGE", at(plus(R1, 1), 2)))

# A 24-hour range that starts before 13:00 and ends after noon (#3).
case("en", R1, "Lunch 11:30-1:30", E("11:30-1:30", at(today, 11, 30), "RANGE", at(today, 13, 30)))
case("en", R1, "Call 10:30-1:00", E("10:30-1:00", at(today, 10, 30), "RANGE", at(today, 13, 0)))
case("en", R1, "Meet 12:00-1:00", E("12:00-1:00", at(today, 12, 0), "RANGE", at(today, 13, 0)))

out = "extraction/src/test/resources/margin/cases.tsv"
os.makedirs(os.path.dirname(out), exist_ok=True)
with open(out, "w", encoding="utf-8") as f:
    f.write("# lang\tref\torder\ttext\texpected\n")
    f.write("\n".join(ROWS) + "\n")
print(len(ROWS), "cases")
