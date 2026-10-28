#import <UIKit/UIKit.h>

NS_ASSUME_NONNULL_BEGIN

@interface GDTApplicationDelegate : NSObject <UIApplicationDelegate, UIWindowSceneDelegate>
@end

@interface GDTViewController : UIViewController
@end

@interface GDTAppDelegateService : NSObject
@property(class, nonatomic, strong, nullable) GDTViewController *viewController;
@end

NS_ASSUME_NONNULL_END
