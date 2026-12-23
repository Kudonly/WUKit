import Foundation

struct ScheduleSection: Identifiable, Codable, Hashable {
    var number: Int
    var start: String
    var end: String

    var id: Int { number }
}

/// 一门课。周次来自教务的 `zc` 字段，空集合表示每周都上。
struct Course: Identifiable, Codable, Hashable {
    var id: UUID
    var name: String
    var teacher: String
    var room: String
    /// 上课班级（教务 jxbmc），可能为空。
    var className: String
    /// 1 = 周一 … 7 = 周日
    var weekday: Int
    var startSection: Int
    var endSection: Int
    /// 0…5，对应课表调色板
    var colorIndex: Int
    var weeks: Set<Int>
    /// 按周次给出的上课地点（教务 jxcdmc2），例如 7 → 北主楼805。
    var roomWeeks: [Int: String]

    var span: Int { max(1, endSection - startSection + 1) }

    func occurs(in week: Int) -> Bool {
        weeks.isEmpty || weeks.contains(week)
    }

    /// 指定周次的上课地点；空字符串表示教务在该周没有分配地点。
    func roomForWeek(_ week: Int?) -> String {
        guard let week, !roomWeeks.isEmpty else { return room }
        return roomWeeks[week] ?? room
    }

    /// 详情页的完整地点摘要，与安卓 roomSummary 一致。
    func roomSummary() -> String {
        guard !roomWeeks.isEmpty else { return room }
        var byRoom: [String: [Int]] = [:]
        for (week, name) in roomWeeks.sorted(by: { $0.key < $1.key }) {
            byRoom[name, default: []].append(week)
        }
        if byRoom.count == 1 {
            let only = byRoom.keys.first ?? ""
            return only.isEmpty ? "地点待定" : only
        }
        return byRoom.sorted { a, b in
            if a.value.count != b.value.count { return a.value.count > b.value.count }
            return (a.value.first ?? 0) < (b.value.first ?? 0)
        }
        .map { name, weeks in
            let label = name.isEmpty ? "地点待定" : name
            return "\(label) [\(Course.formatWeekRuns(weeks))周]"
        }
        .joined(separator: " ")
    }

    static func formatWeekRuns(_ weeks: [Int]) -> String {
        let sorted = Array(Set(weeks)).sorted()
        guard !sorted.isEmpty else { return "" }
        var ranges: [(Int, Int)] = []
        var start = sorted[0]
        var previous = start
        for week in sorted.dropFirst() {
            if week == previous + 1 {
                previous = week
            } else {
                ranges.append((start, previous))
                start = week
                previous = week
            }
        }
        ranges.append((start, previous))
        return ranges.map { $0.0 == $0.1 ? "\($0.0)" : "\($0.0)-\($0.1)" }.joined(separator: ",")
    }

    init(
        id: UUID = UUID(),
        name: String,
        teacher: String = "",
        room: String = "",
        className: String = "",
        weekday: Int,
        startSection: Int,
        endSection: Int,
        colorIndex: Int = 0,
        weeks: Set<Int> = [],
        roomWeeks: [Int: String] = [:]
    ) {
        self.id = id
        self.name = name
        self.teacher = teacher
        self.room = room
        self.className = className
        self.weekday = weekday
        self.startSection = startSection
        self.endSection = endSection
        self.colorIndex = colorIndex
        self.weeks = weeks
        self.roomWeeks = roomWeeks
    }

    private enum CodingKeys: String, CodingKey {
        case id
        case name
        case teacher
        case room
        case className
        case weekday
        case startSection
        case endSection
        case colorIndex
        case weeks
        case roomWeeks
    }

    /// 旧版本存的课没有 weeks / className / roomWeeks 字段：缺了就按默认值读，不能让整份课表解不出来。
    init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        id = try container.decodeIfPresent(UUID.self, forKey: .id) ?? UUID()
        name = try container.decodeIfPresent(String.self, forKey: .name) ?? ""
        teacher = try container.decodeIfPresent(String.self, forKey: .teacher) ?? ""
        room = try container.decodeIfPresent(String.self, forKey: .room) ?? ""
        className = try container.decodeIfPresent(String.self, forKey: .className) ?? ""
        weekday = try container.decodeIfPresent(Int.self, forKey: .weekday) ?? 1
        startSection = try container.decodeIfPresent(Int.self, forKey: .startSection) ?? 1
        endSection = try container.decodeIfPresent(Int.self, forKey: .endSection) ?? startSection
        colorIndex = try container.decodeIfPresent(Int.self, forKey: .colorIndex) ?? 0
        weeks = try container.decodeIfPresent(Set<Int>.self, forKey: .weeks) ?? []
        roomWeeks = try container.decodeIfPresent([Int: String].self, forKey: .roomWeeks) ?? [:]
    }
}

/// 周次锚点：某学期中某一周（默认第 1 周）的周一。学期代码一变就重新推算。
struct WeekAnchor: Codable, Hashable {
    var termCode: String
    var monday: Date
    /// 该 monday 对应的周次（1 表示第 1 周周一）。
    var week: Int

    init(termCode: String, monday: Date, week: Int = 1) {
        self.termCode = termCode
        self.monday = monday
        self.week = week
    }

    private enum CodingKeys: String, CodingKey {
        case termCode
        case monday
        case week
    }

    init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        termCode = try container.decodeIfPresent(String.self, forKey: .termCode) ?? ""
        monday = try container.decodeIfPresent(Date.self, forKey: .monday) ?? Date()
        week = try container.decodeIfPresent(Int.self, forKey: .week) ?? 1
    }
}

enum ScheduleTerm {
    /// 第 1 周周一：第一学期取 9 月 1 日、第二学期取次年 3 月 1 日所在周的周一。
    static func startMonday(termCode: String) -> Date {
        let year = Int(termCode.prefix(4)) ?? Calendar.wk.component(.year, from: Date())
        let second = termCode.hasSuffix("02")
        var components = DateComponents()
        components.year = second ? year + 1 : year
        components.month = second ? 3 : 9
        components.day = 1
        let anchor = Calendar.wk.date(from: components) ?? Date()
        return monday(onOrBefore: anchor)
    }

    /// 这一天所在周的周一。
    static func monday(onOrBefore date: Date) -> Date {
        let start = Calendar.wk.startOfDay(for: date)
        // Calendar 的 weekday：1 是周日、2 是周一。
        let weekday = Calendar.wk.component(.weekday, from: start)
        let offset = (weekday + 5) % 7
        return Calendar.wk.date(byAdding: .day, value: -offset, to: start) ?? start
    }
}

extension Calendar {
    /// 周一为一周第一天的公历。周次计算都走它，免得受系统区域设置影响。
    static let wk: Calendar = {
        var calendar = Calendar(identifier: .gregorian)
        calendar.firstWeekday = 2
        calendar.timeZone = .current
        return calendar
    }()
}
