import XCTest

final class AppConfigurationTests: XCTestCase {
    func testBuiltAppSupportsLandscapeAndKeepsIOS15Minimum() throws {
        let appInfo = try XCTUnwrap(
            builtAppInfo(),
            "The test bundle must resolve the app target's built Info.plist."
        )

        XCTAssertEqual(
            appInfo["MinimumOSVersion"] as? String,
            "15.0",
            "The built app's minimum OS version must remain iOS 15."
        )

        XCTAssertEqual(
            appInfo["LSSupportsGameMode"] as? Bool,
            true,
            "The built app must declare support for Apple's Game Mode."
        )
        XCTAssertEqual(
            appInfo["UIRequiresFullScreen"] as? Bool,
            true,
            "The built app must request full screen on OS versions that honor this key."
        )

        let expectedLandscapeOrientations: Set<String> = [
            "UIInterfaceOrientationLandscapeLeft",
            "UIInterfaceOrientationLandscapeRight"
        ]
        let orientationKeys = [
            "UISupportedInterfaceOrientations~iphone",
            "UISupportedInterfaceOrientations~ipad"
        ]

        for key in orientationKeys {
            guard let configuredOrientations = appInfo[key] as? [String] else {
                XCTFail("The built app is missing the \(key) orientation configuration.")
                continue
            }

            XCTAssertEqual(
                Set(configuredOrientations),
                expectedLandscapeOrientations,
                "The built app must support both landscape orientations for \(key)."
            )
        }
    }

    private func builtAppInfo() -> [String: Any]? {
        let testBundle = Bundle(for: AppConfigurationTests.self)
        guard
            let plistURL = testBundle.url(forResource: "AppUnderTest-Info", withExtension: "plist"),
            let plistData = try? Data(contentsOf: plistURL),
            let propertyList = try? PropertyListSerialization.propertyList(
                from: plistData,
                options: [],
                format: nil
            )
        else {
            return nil
        }

        return propertyList as? [String: Any]
    }
}
