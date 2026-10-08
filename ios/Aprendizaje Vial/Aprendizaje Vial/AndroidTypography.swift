import CoreText
import SwiftUI
import UIKit

enum AndroidTypography {
    private static let weightAxisIdentifier = NSNumber(value: 0x77676874)
    private static let fontCache = NSCache<NSString, UIFont>()

    private static let fontRegistration: Bool = {
        guard let fontURL = Bundle.main.url(forResource: "Roboto-Regular", withExtension: "ttf") else {
            return false
        }

        return CTFontManagerRegisterFontsForURL(fontURL as CFURL, .process, nil)
    }()

    static func registerBundledFont() {
        _ = fontRegistration
    }

    static func font(size: CGFloat, weight: Font.Weight = .regular) -> Font {
        registerBundledFont()

        let weightValue = androidWeight(for: weight)
        let cacheKey = "\(size)-\(weightValue)" as NSString
        if let cachedFont = fontCache.object(forKey: cacheKey) {
            return Font(cachedFont)
        }

        let baseFont = CTFontCreateWithName("Roboto-Regular" as CFString, size, nil)
        let baseDescriptor = CTFontCopyFontDescriptor(baseFont)
        let weightedDescriptor = CTFontDescriptorCreateCopyWithVariation(
            baseDescriptor,
            weightAxisIdentifier as CFNumber,
            weightValue
        )
        let uiFont = UIFont(descriptor: weightedDescriptor as UIFontDescriptor, size: size)
        fontCache.setObject(uiFont, forKey: cacheKey)
        return Font(uiFont)
    }

    private static func androidWeight(for weight: Font.Weight) -> CGFloat {
        switch weight {
        case .ultraLight: return 200
        case .thin: return 100
        case .light: return 300
        case .regular: return 400
        case .medium: return 500
        case .semibold: return 600
        case .bold: return 700
        case .heavy, .black: return 800
        default: return 400
        }
    }
}

extension Font {
    static func android(size: CGFloat, weight: Font.Weight = .regular) -> Font {
        AndroidTypography.font(size: size, weight: weight)
    }
}
