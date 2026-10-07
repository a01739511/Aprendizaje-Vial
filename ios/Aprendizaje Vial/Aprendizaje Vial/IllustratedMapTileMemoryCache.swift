actor IllustratedMapByteCostCache<Key: Hashable & Sendable, Value: Sendable> {
    private let byteBudget: Int
    private var entries: [Key: Entry] = [:]
    private var accessClock: UInt64 = 0
    private(set) var currentCost = 0

    init(byteBudget: Int) {
        precondition(byteBudget >= 0)
        self.byteBudget = byteBudget
    }

    func value(for key: Key) -> Value? {
        guard var entry = entries[key] else { return nil }
        accessClock &+= 1
        entry.lastAccess = accessClock
        entries[key] = entry
        return entry.value
    }

    func insert(_ value: Value, for key: Key, cost: Int) {
        precondition(cost >= 0)
        remove(key)
        guard cost <= byteBudget, byteBudget > 0 else { return }

        while currentCost + cost > byteBudget,
              let oldestKey = entries.min(by: { $0.value.lastAccess < $1.value.lastAccess })?.key {
            remove(oldestKey)
        }

        accessClock &+= 1
        entries[key] = Entry(value: value, cost: cost, lastAccess: accessClock)
        currentCost += cost
    }

    private func remove(_ key: Key) {
        guard let removed = entries.removeValue(forKey: key) else { return }
        currentCost -= removed.cost
    }

    private struct Entry {
        let value: Value
        let cost: Int
        var lastAccess: UInt64
    }
}
