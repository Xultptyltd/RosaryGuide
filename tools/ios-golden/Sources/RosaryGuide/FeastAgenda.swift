import Foundation
struct FeastAgenda {
    struct Section: Identifiable {
        let title: String
        let items: [DatedFeast]
        var id: String { title }
    }
    let sections: [Section]

    init(items: [DatedFeast], selectedDay: Date, today: Date = Date(), calendar: Calendar = .current) {
        let start = calendar.startOfDay(for: selectedDay)
        let weekEnd = calendar.dateInterval(of: .weekOfYear, for: start)?.end
            ?? calendar.date(byAdding: .day, value: 7, to: start) ?? start
        let monthEnd = calendar.dateInterval(of: .month, for: start)?.end
            ?? calendar.date(byAdding: .month, value: 1, to: start) ?? start
        let nextMonthEnd = calendar.date(byAdding: .month, value: 1, to: monthEnd) ?? monthEnd
        let yearEnd = calendar.dateInterval(of: .year, for: start)?.end
            ?? calendar.date(byAdding: .year, value: 1, to: start) ?? start
        let horizon = calendar.date(byAdding: .year, value: 1, to: yearEnd) ?? yearEnd
        let upcoming = items.filter { $0.date >= start && $0.date < horizon }.sorted {
            $0.date == $1.date ? $0.id < $1.id : $0.date < $1.date
        }
        let selected = upcoming.filter { calendar.isDate($0.date, inSameDayAs: start) }
        let focus: [DatedFeast]
        if !selected.isEmpty {
            focus = selected
        } else if let next = upcoming.first, next.date < monthEnd {
            focus = upcoming.filter { calendar.isDate($0.date, inSameDayAs: next.date) }
        } else {
            focus = []
        }
        var result: [Section] = []
        if !focus.isEmpty {
            let title = selected.isEmpty ? "Next"
                : calendar.isDate(start, inSameDayAs: today) ? "Today" : ""
            result.append(Section(title: title, items: focus))
        }
        let focusedIDs = Set(focus.map(\.id))
        let remaining = upcoming.filter { !focusedIDs.contains($0.id) }
        let titles = ["This week", "This month", "Next month", "Later this year", "Next year"]
        var buckets = Array(repeating: [DatedFeast](), count: titles.count)
        for item in remaining {
            let index: Int
            if item.date < weekEnd && item.date < monthEnd { index = 0 }
            else if item.date < monthEnd { index = 1 }
            else if item.date < nextMonthEnd { index = 2 }
            else if item.date < yearEnd { index = 3 }
            else { index = 4 }
            buckets[index].append(item)
        }
        for index in titles.indices where !buckets[index].isEmpty {
            result.append(Section(title: titles[index], items: buckets[index]))
        }
        sections = result
    }
}

/// Month cells aligned to the user's first weekday, without dates from adjacent months.
struct FeastMonthLayout {
    let cells: [Date?]
    var rows: Int { cells.count / 7 }
    init(month: Date, calendar: Calendar = .current) {
        guard
            let start = calendar.dateInterval(of: .month, for: month)?.start,
            let count = calendar.range(of: .day, in: .month, for: start)?.count
        else {
            cells = []
            return
        }
        let leading = (calendar.component(.weekday, from: start) - calendar.firstWeekday + 7) % 7
        var days = Array<Date?>(repeating: nil, count: leading)
        days += (0..<count).map { calendar.date(byAdding: .day, value: $0, to: start) }
        days += Array<Date?>(repeating: nil, count: (7 - days.count % 7) % 7)
        cells = days
    }
}

