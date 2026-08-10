#!/usr/bin/env python3

import importlib.util
import pathlib
import unittest


SCRIPT_PATH = pathlib.Path(__file__).with_name("r2_patch_sidebar_top_music_2_foo_bridge.py")


class FooBridgePatchTest(unittest.TestCase):
    def load_module(self):
        spec = importlib.util.spec_from_file_location("foo_bridge_patch", SCRIPT_PATH)
        if spec is None or spec.loader is None:
            self.fail("unable to load FooDisplay patch module")
        module = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(module)
        return module

    def test_replaces_broken_reflection_with_display_aware_direct_lookup(self):
        module = self.load_module()
        source = """
.method static constructor <clinit>()V
    .locals 1
    const-string v0, "getFooableWinAtPointLocked"
    invoke-virtual {v0}, Ljava/lang/Class;->getDeclaredMethod()Ljava/lang/reflect/Method;
    new-instance v0, Lcom/android/server/wm/FooDisplay$FloatView$5;
    invoke-direct {v0}, Lcom/android/server/wm/FooDisplay$FloatView$5;-><init>()V
    sput-object v0, Lcom/android/server/wm/FooDisplay$FloatView;->CUBIC_OUT:Landroid/view/animation/Interpolator;
    new-instance v0, Lcom/android/server/wm/FooDisplay$FloatView$6;
    invoke-direct {v0}, Lcom/android/server/wm/FooDisplay$FloatView$6;-><init>()V
    sput-object v0, Lcom/android/server/wm/FooDisplay$FloatView;->BACK_OUT:Landroid/view/animation/Interpolator;
    return-void
.end method

.method private getFooableWinAtPointLocked(FF)Lcom/android/server/wm/WindowState;
    .locals 1
    sget-object v0, Lcom/android/server/wm/FooDisplay$FloatView;->sGetFooWin:Ljava/lang/reflect/Method;
    return-object v0
.end method
""".lstrip()

        patched = module.patch_foo_display_smali(source)

        self.assertNotIn("getDeclaredMethod", patched)
        lookup = module.extract_method(
            patched,
            ".method private getFooableWinAtPointLocked(FF)Lcom/android/server/wm/WindowState;",
        )
        self.assertIn("WindowManagerService;->mRoot", lookup)
        self.assertIn("RootWindowContainer;->getDisplayContent(I)", lookup)
        self.assertIn("DisplayContentSmtEx;->getFooableWinAtPointLocked(FF)", lookup)
        self.assertNotIn("Ljava/lang/reflect/Method;->invoke", lookup)

    def test_rejects_input_without_expected_methods(self):
        module = self.load_module()
        with self.assertRaisesRegex(ValueError, "expected exactly one"):
            module.patch_foo_display_smali(".class public LFoo;\n")


if __name__ == "__main__":
    unittest.main()
