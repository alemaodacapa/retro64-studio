import pathlib, unittest, xml.etree.ElementTree as E
ROOT=pathlib.Path(__file__).resolve().parents[2]
RES=ROOT/"app/src/main/res"
ID="{http://schemas.android.com/apk/res/android}id"
VIS="{http://schemas.android.com/apk/res/android}visibility"
def node(root,name): return next(n for n in root.iter() if n.get(ID)==f"@+id/{name}")
class LayoutTest(unittest.TestCase):
    def test_home_footer_and_ad_are_separate(self):
        root=E.parse(RES/"layout/gallery_activity.xml").getroot()
        column=node(root,"retro64Column")
        self.assertIn(node(root,"retro64CollectionPane"),list(column))
        self.assertIn(node(root,"retro64BannerSlot"),list(column))
        self.assertIn(node(root,"retro64Footer"),list(column))
        self.assertIn(node(root,"gridview"),list(node(root,"retro64CollectionPane")))
        self.assertEqual(node(root,"retro64BannerSlot").get(VIS),"gone")
    def test_editor_has_cancel_outside_game_viewport(self):
        root=E.parse(RES/"layout/game_activity.xml").getroot()
        viewport=node(root,"retro64GameViewport")
        self.assertNotIn(node(root,"retro64GameEdit"),list(viewport.iter()))
        self.assertNotIn(node(root,"retro64GameEditCancel"),list(viewport.iter()))
        self.assertEqual(node(root,"retro64GameEditCancel").get(VIS),"gone")
    def test_landscape_game_and_controls_are_separate(self):
        root=E.parse(RES/"layout-land/game_activity.xml").getroot()
        pane=node(root,"retro64LandscapeLayout")
        self.assertIn(node(root,"retro64GameViewport"),list(pane))
        self.assertIn(node(root,"gameOverlay"),list(pane))
        self.assertNotIn(node(root,"gameOverlay"),list(node(root,"retro64GameViewport").iter()))
    def test_all_new_icons_are_xml(self):
        icons=list((RES/"drawable").glob("retro64_icon_*.xml"))
        self.assertGreaterEqual(len(icons),9)
        for icon in icons:self.assertEqual(E.parse(icon).getroot().tag,"vector")
