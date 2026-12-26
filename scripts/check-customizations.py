"""Guard the fork-specific behavior before and after an upstream merge."""
from pathlib import Path
import argparse
import zipfile

ROOT = Path(__file__).resolve().parents[1]
FEATURES = ROOT / 'composeApp/src/commonMain/kotlin/com/nuvio/app/features'


def check():
    controls = ROOT / 'composeApp/src/desktopMain/resources/player-ui/controls.js'
    assert 'const standardMaxVolumeLevel = maxVolumeLevel;' in controls.read_text()
    assert 'const maxVolumeLevel = 2;' in controls.read_text()
    updater = ROOT / 'composeApp/src/desktopMain/kotlin/com/nuvio/app/features/updater/AppUpdaterPlatform.desktop.kt'
    assert 'owner = "helox07"' in updater.read_text()
    for name in ('DetailMetaInfo.kt', 'DesktopDetailHero.kt', 'TabletDetailHero.kt', 'HomeHeroMetaRows.kt', 'HomePosterHoverPreview.kt'):
        text = next(FEATURES.rglob(name)).read_text(encoding='utf-8')
        assert 'rememberImdbTitle(' in text, name
        assert 'imdbLinkModifier(' in text, name
        assert 'CompositionLocalProvider(LocalImdbTitle provides imdbTitle)' in text, name
    episodes = next(FEATURES.rglob('DetailSeriesContent.kt')).read_text()
    assert 'imdbLinkModifier(ImdbTitle(imdbId, rating))' in episodes
    assert not list((ROOT / 'composeApp/src').rglob('*.rej'))
    return controls


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--jar', type=Path)
    args = parser.parse_args()
    controls = check()
    if args.jar:
        with zipfile.ZipFile(args.jar) as archive:
            assert archive.read('player-ui/controls.js') == controls.read_bytes()
            entries = archive.namelist()
            assert any(name.endswith('/ImdbLinksKt.class') for name in entries)
            assert archive.testzip() is None
    print('Custom volume, IMDb entry points and fork updater checks passed.')
