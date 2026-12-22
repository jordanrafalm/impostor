import SwiftUI
import ComposeApp
import FirebaseCore
import FirebaseAnalytics
import FirebaseAuth
import FirebaseAppCheck
import Foundation
import CryptoKit
import Security
import StoreKit
import UIKit
import UserNotifications

@main
struct iosApp: App {
    init() {
        if Bundle.main.path(forResource: "GoogleService-Info", ofType: "plist") != nil {
            if OnlineHTTP.enabled { AppCheck.setAppCheckProviderFactory(OnlineAttestation()) }
            FirebaseApp.configure()
        }
        StoreKitBridge.install()
        DuelSnapshotBridge.install()
        AppUpdateLookup.install()
        NotificationTapTracker.install()
    }

    var body: some Scene {
        WindowGroup {
            ComposeRootView()
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .ignoresSafeArea(.all)
        }
    }
}

// A synchronous, in-process bridge. Neither request nor response is logged.
private final class DuelSnapshotBridge {
    private static let requestName = Notification.Name("com.impostor.duel.snapshot.request")
    private static let responseName = Notification.Name("com.impostor.duel.snapshot.response")
    private static let service = "com.impostor.duel.snapshot"
    private static let keyAccount = "key.v1"
    private static let snapshotAccount = "snapshot.v1"
    private static let header = Data([0x44, 0x55, 0x45, 0x4c, 1])
    private static var shared: DuelSnapshotBridge?
    private let lock = NSLock()
    private var observer: NSObjectProtocol?

    static func install() {
        shared = DuelSnapshotBridge()
    }

    private init() {
        observer = NotificationCenter.default.addObserver(
            forName: Self.requestName, object: nil, queue: nil
        ) { [weak self] notification in
            self?.handle(notification)
        }
    }

    private func handle(_ notification: Notification) {
        guard let values = notification.userInfo,
              let requestId = values["requestId"] as? String,
              let action = values["action"] as? String else { return }
        lock.lock()
        let response: [String: Any]
        switch action {
        case "read":
            response = read()
        case "write":
            if let snapshot = values["snapshot"] as? String {
                response = ["status": write(snapshot) ? "success" : "failure"]
            } else {
                response = ["status": "failure"]
            }
        case "delete":
            response = ["status": delete() ? "success" : "failure"]
        default:
            response = ["status": "failure"]
        }
        lock.unlock()
        var payload = response
        payload["requestId"] = requestId
        NotificationCenter.default.post(name: Self.responseName, object: nil, userInfo: payload)
    }

    private func query(_ account: String) -> [String: Any] {
        [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: Self.service,
            kSecAttrAccount as String: account,
            kSecAttrSynchronizable as String: false,
        ]
    }

    private func load(_ account: String) -> (OSStatus, Data?) {
        var attributes = query(account)
        attributes[kSecReturnData as String] = true
        attributes[kSecMatchLimit as String] = kSecMatchLimitOne
        var item: CFTypeRef?
        let status = SecItemCopyMatching(attributes as CFDictionary, &item)
        return (status, item as? Data)
    }

    private func save(_ data: Data, account: String) -> OSStatus {
        let status = SecItemUpdate(query(account) as CFDictionary, [kSecValueData as String: data] as CFDictionary)
        guard status == errSecItemNotFound else { return status }
        var attributes = query(account)
        attributes[kSecValueData as String] = data
        attributes[kSecAttrAccessible as String] = kSecAttrAccessibleWhenUnlockedThisDeviceOnly
        return SecItemAdd(attributes as CFDictionary, nil)
    }

    private func read() -> [String: Any] {
        let (status, stored) = load(Self.snapshotAccount)
        if status == errSecItemNotFound { return ["status": "empty"] }
        if status == errSecDecode { return ["status": "invalid"] }
        guard status == errSecSuccess else { return ["status": "unavailable"] }
        guard let stored, stored.count >= Self.header.count + 12 + 16,
              stored.prefix(Self.header.count) == Self.header else { return ["status": "invalid"] }
        let (keyStatus, keyData) = load(Self.keyAccount)
        if keyStatus == errSecItemNotFound || keyStatus == errSecDecode { return ["status": "invalid"] }
        guard keyStatus == errSecSuccess else { return ["status": "unavailable"] }
        guard let keyData, keyData.count == 32 else { return ["status": "invalid"] }
        do {
            let box = try AES.GCM.SealedBox(combined: stored.dropFirst(Self.header.count))
            let plain = try AES.GCM.open(box, using: SymmetricKey(data: keyData), authenticating: Self.header)
            guard let snapshot = String(data: plain, encoding: .utf8) else { return ["status": "invalid"] }
            return ["status": "available", "snapshot": snapshot]
        } catch {
            return ["status": "invalid"]
        }
    }

    private func write(_ snapshot: String) -> Bool {
        let (keyStatus, existingKey) = load(Self.keyAccount)
        var keyData: Data
        if keyStatus == errSecSuccess, let existingKey, existingKey.count == 32 {
            keyData = existingKey
        } else if keyStatus == errSecItemNotFound {
            // Do not create a replacement key for an orphaned snapshot.
            guard load(Self.snapshotAccount).0 == errSecItemNotFound else { return false }
            keyData = Data(count: 32)
            let randomStatus = keyData.withUnsafeMutableBytes { bytes in
                SecRandomCopyBytes(kSecRandomDefault, bytes.count, bytes.baseAddress!)
            }
            guard randomStatus == errSecSuccess, save(keyData, account: Self.keyAccount) == errSecSuccess else {
                return false
            }
        } else {
            return false
        }
        do {
            let sealed = try AES.GCM.seal(Data(snapshot.utf8), using: SymmetricKey(data: keyData), authenticating: Self.header)
            guard let combined = sealed.combined else { return false }
            return save(Self.header + combined, account: Self.snapshotAccount) == errSecSuccess
        } catch {
            return false
        }
    }

    private func delete() -> Bool {
        let snapshotStatus = SecItemDelete(query(Self.snapshotAccount) as CFDictionary)
        guard snapshotStatus == errSecSuccess || snapshotStatus == errSecItemNotFound else { return false }
        let keyStatus = SecItemDelete(query(Self.keyAccount) as CFDictionary)
        return keyStatus == errSecSuccess || keyStatus == errSecItemNotFound
    }
}

@MainActor
private final class AppUpdateLookup {
    private static var shared: AppUpdateLookup?
    private var observer: NSObjectProtocol?

    static func install() {
        shared = AppUpdateLookup()
    }

    private init() {
        observer = NotificationCenter.default.addObserver(
            forName: Notification.Name("com.impostor.update.request"),
            object: nil,
            queue: .main
        ) { notification in
            guard let requestId = notification.userInfo?["requestId"] as? String else { return }
            Task { @MainActor in
                let result = await Self.lookup()
                var response = result
                response["requestId"] = requestId
                NotificationCenter.default.post(
                    name: Notification.Name("com.impostor.update.response"),
                    object: nil,
                    userInfo: response
                )
            }
        }
    }

    private static func lookup() async -> [String: Any] {
        guard let country = await Storefront.current?.countryCode,
              country.count == 3,
              country.allSatisfy({ $0.isASCII && $0.isLetter }),
              let region = Locale(identifier: "und_\(country)").region?.identifier,
              region.count == 2,
              region.allSatisfy({ $0.isASCII && $0.isLetter }) else {
            print("App update check unavailable: no valid App Store storefront")
            return [:]
        }
        var components = URLComponents(string: "https://itunes.apple.com/lookup")
        components?.queryItems = [
            URLQueryItem(name: "id", value: "6811896797"),
            URLQueryItem(name: "country", value: region)
        ]
        guard let url = components?.url else {
            print("App update check failed: invalid lookup URL")
            return [:]
        }
        var request = URLRequest(url: url)
        request.timeoutInterval = 3
        do {
            let (data, response) = try await URLSession.shared.data(for: request)
            guard (response as? HTTPURLResponse)?.statusCode == 200,
                  let json = try JSONSerialization.jsonObject(with: data) as? [String: Any],
                  let results = json["results"] as? [[String: Any]],
                  results.count == 1, let result = results.first,
                  (result["trackId"] as? NSNumber)?.int64Value == 6811896797,
                  let version = result["version"] as? String else {
                print("App update check failed: invalid App Store response")
                return [:]
            }
            var payload: [String: Any] = ["version": version]
            if let minimum = result["minimumOsVersion"] {
                payload["minimumOs"] = minimum as? String ?? "invalid"
            }
            return payload
        } catch {
            print("App update check failed: \(error.localizedDescription)")
            return [:]
        }
    }
}

@MainActor
private final class StoreKitBridge {
    private static let requestName = Notification.Name("com.impostor.storekit.request")
    private static let responseName = Notification.Name("com.impostor.storekit.response")
    private static let entitlementUpdateName = Notification.Name("com.impostor.storekit.entitlementUpdate")
    private static let monthlyProductId = "com.impostor.app.premium.monthly"
    private static let yearlyProductId = "com.impostor.app.premium.yearly"
    private static let productIds: Set<String> = [monthlyProductId, yearlyProductId]
    private static var shared: StoreKitBridge?

    private var observer: NSObjectProtocol?
    private var updatesTask: Task<Void, Never>?

    static func install() {
        shared = StoreKitBridge()
    }

    private init() {
        observer = NotificationCenter.default.addObserver(
            forName: Self.requestName,
            object: nil,
            queue: .main,
        ) { [weak self] notification in
            Task { @MainActor in
                await self?.handle(notification)
            }
        }
        updatesTask = Task {
            for await result in StoreKit.Transaction.updates {
                await self.handle(transactionResult: result)
            }
        }
    }

    deinit {
        if let observer {
            NotificationCenter.default.removeObserver(observer)
        }
        updatesTask?.cancel()
    }

    private func handle(_ notification: Notification) async {
        guard
            let values = notification.userInfo,
            let requestId = values["requestId"] as? String,
            let action = values["action"] as? String
        else { return }
        let requestedProductId = values["productId"] as? String

        do {
            switch action {
            case "load":
                guard let productId = requestedProductId, Self.productIds.contains(productId) else {
                    respond(requestId, ["status": "error", "error": "unavailable"])
                    return
                }
                let loadedProducts = try await Product.products(for: [productId])
                guard let product = loadedProducts.first(where: { $0.id == productId }) else {
                    respond(requestId, ["status": "error", "error": "unavailable"])
                    return
                }
                var payload: [String: Any] = [
                    "status": "success",
                    "productId": product.id,
                    "title": product.displayName,
                    "price": product.displayPrice,
                    "period": periodLabel(product.subscription?.subscriptionPeriod),
                ]
                if let subscription = product.subscription,
                   subscription.introductoryOffer == nil,
                   subscription.subscriptionPeriod.value == 1,
                   ((productId == Self.monthlyProductId && subscription.subscriptionPeriod.unit == .month) ||
                    (productId == Self.yearlyProductId && subscription.subscriptionPeriod.unit == .year)),
                   !product.price.isNaN, product.price > 0,
                   !product.priceFormatStyle.currencyCode.isEmpty {
                    payload["comparisonPrice"] = NSDecimalNumber(decimal: product.price)
                    payload["comparisonCurrency"] = product.priceFormatStyle.currencyCode
                }
                respond(requestId, payload)
            case "purchase":
                guard let productId = requestedProductId, Self.productIds.contains(productId) else {
                    respond(requestId, ["status": "error", "error": "unavailable"])
                    return
                }
                let refreshedProducts = try await Product.products(for: [productId])
                let product = refreshedProducts.first(where: { $0.id == productId })
                guard let product, product.id == productId else {
                    respond(requestId, ["status": "error", "error": "unavailable"])
                    return
                }
                switch try await product.purchase() {
                case .success(let verification):
                    await respondVerified(requestId, verification, expectedProductId: productId)
                case .userCancelled:
                    respond(requestId, ["status": "error", "error": "cancelled"])
                case .pending:
                    respond(requestId, ["status": "error", "error": "pending"])
                @unknown default:
                    respond(requestId, ["status": "error", "error": "failed"])
                }
            case "restore":
                try await AppStore.sync()
                respond(requestId, await currentStoreEntitlement())
            case "reconcile":
                respond(requestId, await currentStoreEntitlement())
            case "monthlyPriceNotice":
                respond(requestId, try await monthlyPriceNotice())
            case "manage":
                guard let url = URL(string: "https://apps.apple.com/account/subscriptions") else {
                    respond(requestId, ["status": "error", "error": "unavailable"])
                    return
                }
                UIApplication.shared.open(url) { opened in
                    self.respond(requestId, ["status": opened ? "success" : "error", "error": "unavailable"])
                }
            default:
                respond(requestId, ["status": "error", "error": "failed"])
            }
        } catch {
            respond(requestId, ["status": "error", "error": "store_unavailable"])
        }
    }

    private func handle(transactionResult: VerificationResult<StoreKit.Transaction>) async {
        guard case .verified(let transaction) = transactionResult, Self.productIds.contains(transaction.productID) else {
            return
        }
        NotificationCenter.default.post(
            name: Self.entitlementUpdateName,
            object: nil,
            userInfo: entitlementPayload(for: transaction),
        )
        await transaction.finish()
    }

    private func respondVerified(
        _ requestId: String,
        _ verification: VerificationResult<StoreKit.Transaction>,
        expectedProductId: String
    ) async {
        guard case .verified(let transaction) = verification else {
            respond(requestId, ["status": "error", "error": "unverified"])
            return
        }
        guard transaction.productID == expectedProductId else {
            respond(requestId, ["status": "error", "error": "failed"])
            return
        }
        await transaction.finish()
        respond(requestId, entitlementPayload(for: transaction))
    }

    private func currentStoreEntitlement() async -> [String: Any] {
        var fallbackStatus = "locked"
        for await result in StoreKit.Transaction.currentEntitlements {
            guard case .verified(let transaction) = result, Self.productIds.contains(transaction.productID) else {
                continue
            }
            let payload = entitlementPayload(for: transaction)
            if payload["status"] as? String == "active" {
                return payload
            }
            fallbackStatus = payload["status"] as? String ?? fallbackStatus
        }
        return ["status": fallbackStatus]
    }

    private func monthlyPriceNotice() async throws -> [String: Any] {
        // The offer API is required to rule out discounted next periods.
        guard #available(iOS 18.0, *) else { return ["status": "unknown"] }
        let products = try await Product.products(for: [Self.monthlyProductId])
        guard products.count == 1, let product = products.first,
              product.id == Self.monthlyProductId,
              let subscription = product.subscription,
              subscription.subscriptionPeriod.unit == .month,
              subscription.subscriptionPeriod.value == 1 else {
            return ["status": "unknown"]
        }
        let statuses = try await subscription.status
        if statuses.isEmpty { return ["status": "ineligible"] }
        // Do not guess which subscription is authoritative if there is more than one.
        guard statuses.count == 1, let status = statuses.first else { return ["status": "unknown"] }
        guard case .verified(let transaction) = status.transaction,
              case .verified(let renewal) = status.renewalInfo else {
            return ["status": "unknown"]
        }
        guard renewal.originalTransactionID == transaction.originalID,
              let expiration = transaction.expirationDate else {
            return ["status": "unknown"]
        }
        guard status.state == .subscribed,
              transaction.productID == Self.monthlyProductId,
              transaction.revocationDate == nil,
              expiration > Date(),
              renewal.currentProductID == Self.monthlyProductId,
              renewal.willAutoRenew,
              renewal.offer == nil else {
            return ["status": "ineligible"]
        }
        guard let nextProduct = renewal.autoRenewPreference else { return ["status": "unknown"] }
        guard nextProduct == Self.monthlyProductId else { return ["status": "ineligible"] }
        let currentCurrency = product.priceFormatStyle.currencyCode
        guard let renewalCurrency = renewal.currency?.identifier,
              !currentCurrency.isEmpty, renewalCurrency == currentCurrency,
              let renewalPrice = renewal.renewalPrice,
              !renewalPrice.isNaN, !product.price.isNaN,
              renewalPrice >= 0, product.price > 0 else {
            return ["status": "unknown"]
        }
        guard renewalPrice < product.price else { return ["status": "ineligible"] }
        let formattedRenewalPrice = renewalPrice.formatted(product.priceFormatStyle)
        guard !formattedRenewalPrice.isEmpty, !product.displayPrice.isEmpty else {
            return ["status": "unknown"]
        }
        return [
            "status": "eligible",
            "renewalPrice": formattedRenewalPrice,
            "currentPrice": product.displayPrice,
        ]
    }

    private func entitlementPayload(for transaction: StoreKit.Transaction) -> [String: Any] {
        if transaction.revocationDate != nil {
            return ["status": "revoked"]
        }
        if let expirationDate = transaction.expirationDate, expirationDate <= Date() {
            return ["status": "expired"]
        }
        var payload: [String: Any] = ["status": "active"]
        if let expirationDate = transaction.expirationDate {
            payload["expiresAtMillis"] = Int64(expirationDate.timeIntervalSince1970 * 1000)
        }
        return payload
    }

    private func periodLabel(_ period: Product.SubscriptionPeriod?) -> String {
        guard let period else { return "1 month" }
        switch period.unit {
        case .day: return "\(period.value) day"
        case .week: return "\(period.value) week"
        case .month: return "\(period.value) month"
        case .year: return "\(period.value) year"
        @unknown default: return "\(period.value) period"
        }
    }

    private func respond(_ requestId: String, _ values: [String: Any]) {
        var payload = values
        payload["requestId"] = requestId
        NotificationCenter.default.post(name: Self.responseName, object: nil, userInfo: payload)
    }
}

private struct ComposeRootView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        #if DEBUG
        let debugUnlockCategories = true
        #else
        let debugUnlockCategories = false
        #endif
        let viewController = MainViewControllerKt.MainViewController(debugUnlockCategories: debugUnlockCategories, bridge: OnlineHTTP.enabled ? OnlineHTTP() : nil)
        viewController.modalPresentationStyle = .fullScreen
        viewController.additionalSafeAreaInsets = .zero
        return viewController
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {
    }
}

private final class NotificationTapTracker: NSObject, UNUserNotificationCenterDelegate {
    private static var shared: NotificationTapTracker?

    static func install() {
        let tracker = NotificationTapTracker()
        shared = tracker
        UNUserNotificationCenter.current().delegate = tracker
    }

    func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        didReceive response: UNNotificationResponse,
        withCompletionHandler completionHandler: @escaping () -> Void
    ) {
        let id = response.notification.request.identifier
        let type: String
        if id == "nye-2026" {
            type = "nye_2026"
        } else if id.hasPrefix("online-solo-") {
            type = "online_promo"
        } else {
            type = "party_reminder"
        }
        Analytics.logEvent("notification_clicked", parameters: ["notification_type": type])
        completionHandler()
    }
}

private final class OnlineAttestation: NSObject, AppCheckProviderFactory {
    func createProvider(with app: FirebaseApp) -> AppCheckProvider? {
        #if DEBUG
        return AppCheckDebugProvider(app: app)
        #else
        return AppAttestProvider(app: app)
        #endif
    }
}

private final class OnlineHTTP: NSObject, OnlineBridge, URLSessionTaskDelegate {
    static var enabled: Bool { MainViewControllerKt.onlineEndpoint().hasPrefix("https://") }

    func urlSession(_ session: URLSession, task: URLSessionTask,
                    willPerformHTTPRedirection response: HTTPURLResponse,
                    newRequest request: URLRequest, completionHandler: @escaping (URLRequest?) -> Void) {
        completionHandler(nil)
    }

    func post(body: String, completion: @escaping (String) -> Void) {
        Task { @MainActor in
            guard FirebaseApp.app() != nil, let url = URL(string: MainViewControllerKt.onlineEndpoint())
                else { completion(""); return }
            do {
                let deleting = body == #"{"op":"DELETE_ACCOUNT"}"#
                let deleted = #"{"deleted":true}"#
                let auth = Auth.auth()
                if deleting && auth.currentUser == nil { completion(deleted); return }
                let attestation = try await AppCheck.appCheck().token(forcingRefresh: false)
                if !deleting && auth.currentUser == nil { _ = try await auth.signInAnonymously() }
                guard let user = auth.currentUser, !deleting || user.isAnonymous else { completion(""); return }
                let token = try await user.getIDToken()
                var request = URLRequest(url: url, timeoutInterval: 15)
                request.httpMethod = "POST"
                request.httpBody = Data(body.utf8)
                request.setValue("application/json", forHTTPHeaderField: "Content-Type")
                request.setValue("Bearer " + token, forHTTPHeaderField: "Authorization")
                request.setValue(attestation.token, forHTTPHeaderField: "X-Firebase-AppCheck")
                if let payload = try JSONSerialization.jsonObject(with: Data(body.utf8)) as? [String: Any],
                   payload["op"] as? String == "START" {
                    for await result in StoreKit.Transaction.currentEntitlements {
                        if case let .verified(transaction) = result,
                           ["com.impostor.app.premium.monthly","com.impostor.app.premium.yearly"].contains(transaction.productID) {
                            request.setValue("ios:" + result.jwsRepresentation, forHTTPHeaderField: "X-Store-Proof")
                            break
                        }
                    }
                }
                let session = URLSession(configuration: .ephemeral, delegate: self, delegateQueue: nil)
                defer { session.finishTasksAndInvalidate() }
                let (data, response) = try await session.data(for: request)
                guard (response as? HTTPURLResponse)?.statusCode == 200 else { completion(""); return }
                let result = String(decoding: data, as: UTF8.self)
                if deleting {
                    guard result.trimmingCharacters(in: .whitespacesAndNewlines) == deleted,
                          user.isAnonymous, auth.currentUser?.uid == user.uid else { completion(""); return }
                    try await user.delete()
                }
                completion(result)
            } catch { completion("") }
        }
    }
}
