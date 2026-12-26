"""Runs the compatibility scene in the real game client with a set of other mods.

    run.py <name> <scene file> [--mods sodium.jar,...] [--backend vulkan|opengl] [--shader pack.zip]

Needs a client made by fetch.py in $COMPAT_HOME, the other mods in $COMPAT_HOME/mods and shader packs in
$COMPAT_HOME/shaders. Pictures and the log land in $COMPAT_HOME/runs/<name>.
"""
import argparse, json, os, pathlib, shutil, signal, subprocess, time

home = pathlib.Path(os.environ.get('COMPAT_HOME', '/home/user/compat'))
repo = pathlib.Path(__file__).resolve().parents[2]
a = argparse.ArgumentParser()
a.add_argument('name'); a.add_argument('scene')
a.add_argument('--mods', default=''); a.add_argument('--backend', default='vulkan', choices=['vulkan', 'opengl', 'default'])
a.add_argument('--without-ours', action='store_true', help='to see whether a problem is there without our mod too')
a.add_argument('--any-minecraft', default='', help='ids of mods that refuse this Minecraft version, but should run anyway')
a.add_argument('--config', default='', help='settings files of other mods, by path')
a.add_argument('--shader'); a.add_argument('--minutes', type=float, default=8)
a.add_argument('--profile', action='store_true', help='records a Java flight recording next to the log')
a.add_argument('--size', default='1280x720')
a.add_argument('--world', help='folder of a world to open a copy of, instead of a new one')
a.add_argument('--chat', action='store_true', help='shows the chat in the pictures')
a.add_argument('--subtitles', action='store_true', help='shows what could be heard. The sound itself goes nowhere')
a.add_argument('--gui', type=int, default=2, help='size of the interface, like "GUI Scale" in the settings')
a.add_argument('--view', type=int, default=6, help='how many chunks far the player can see')
a.add_argument('--player', default='Tester', help='name of the player, to join a server with two clients')
a.add_argument('--threads', default='2', help='processor threads for the software renderer')
a = a.parse_args()

run = home / 'runs' / a.name
if run.exists(): shutil.rmtree(run)
(run / 'mods').mkdir(parents=True)
for jar in (repo / 'build/libs').glob('*.jar'): shutil.copy(jar, run / 'mods') if not a.without_ours or 'compat' in jar.name else None
for mod in filter(None, a.mods.split(',')): shutil.copy(home / 'mods' / mod, run / 'mods')
(run / 'options.txt').write_text('\n'.join([
    'version:' + str(json.load(open(home / 'client/versions/26.4.1/version.json'))['world_version'])
    if (home / 'client/versions/26.4.1/version.json').exists() else 'lang:en_us',
    'enableVsync:false', 'maxFps:260', 'inactivityFpsLimit:"afk"', 'pauseOnLostFocus:false', f'guiScale:{a.gui}',
    f'renderDistance:{a.view}', 'simulationDistance:5', 'renderClouds:"false"', 'tutorialStep:none', 'onboardAccessibility:false',
    'skipMultiplayerWarning:true', 'joinedFirstServer:true', 'narrator:0', 'bobView:false', f'showSubtitles:{str(a.subtitles).lower()}', f'soundCategory_master:{1.0 if a.subtitles else 0.0}',
    f'chatVisibility:{0 if a.chat else 2}', 'operatorItemsTab:true', 'telemetryOptInExtra:false', 'musicToast:"never"']) + '\n')
(run / 'config').mkdir()
(run / 'config/fml.toml').write_text('[dependencyOverrides]\n' + ''.join(
    f'{mod} = ["-minecraft"]\n' for mod in filter(None, a.any_minecraft.split(','))))
for file in filter(None, a.config.split(',')): shutil.copy(file, run / 'config')
if a.world: shutil.copytree(a.world, run / 'saves/compat')
if a.shader:
    (run / 'shaderpacks').mkdir()
    shutil.copy(home / 'shaders' / a.shader, run / 'shaderpacks')
    (run / 'config/iris.properties').write_text(f'enableShaders=true\nshaderPack={a.shader}\nmaxShadowRenderDistance=32\n')

launch = json.load(open(home / 'client/launch.json'))
natives = run / 'natives'
values = {'natives_directory': natives, 'classpath': ':'.join(launch['cp']), 'library_directory': home / 'client/libraries',
          'launcher_name': 'compat', 'launcher_version': '1', 'auth_player_name': a.player, 'version_name': launch['version'],
          'game_directory': run, 'assets_root': home / 'client/assets', 'assets_index_name': launch['asset'],
          'auth_uuid': '00000000000000000000000000000001', 'auth_access_token': '0', 'clientid': '', 'auth_xuid': '', 'version_type': 'release'}
def fill(text):
    for k, v in values.items(): text = text.replace('${' + k + '}', str(v))
    return text
command = ['/usr/lib/jvm/java-25-openjdk-amd64/bin/java', '-Xmx3G', f'-Dtsukumogami.scene={os.path.abspath(a.scene)}',
           '-Drenderpearl.vulkan.allowcpudevice=true',
           *(['-XX:StartFlightRecording=settings=profile,filename=run.jfr'] if a.profile else []),
           *map(fill, launch['jvm']), launch['main'], *map(fill, launch['game']), '--graphicsBackend', a.backend.upper(), '--width', a.size.split('x')[0], '--height', a.size.split('x')[1]]
env = dict(os.environ, ALSOFT_DRIVERS='null', LP_NUM_THREADS=a.threads, SDL_VIDEODRIVER='x11', SDL_VIDEO_FORCE_EGL='1', LIBGL_ALWAYS_SOFTWARE='1',
           VK_DRIVER_FILES='/usr/share/vulkan/icd.d/lvp_icd.json')
log = open(run / 'console.log', 'w')
game = subprocess.Popen(['xvfb-run', '-a', '-s', f'-screen 0 {a.size}x24', *command], cwd=run, env=env, stdout=log,
                        stderr=subprocess.STDOUT, start_new_session=True)
def stop(*_):
    """Whoever stops this script wants the game to stop, too. It would keep the processor busy for hours."""
    os.killpg(game.pid, signal.SIGTERM); game.wait()
    raise SystemExit(1)
signal.signal(signal.SIGTERM, stop); signal.signal(signal.SIGINT, stop)
end = time.time() + a.minutes * 60
while (code := game.poll()) is None:
    time.sleep(1)
    text = open(run / 'console.log', errors='replace').read()
    refused = 'Failed to start FML' in text or 'Failed to create window' in text
    if refused or time.time() > end:
        # A mod that can't start leaves a window with the error open.
        os.killpg(game.pid, signal.SIGTERM); game.wait()
        code = 'refused to start' if refused else 'timeout'
        break
lines = open(run / 'console.log', errors='replace').read().splitlines()
print(a.name, 'exit', code, '| pictures', len(list((run / 'screenshots').glob('*.png'))) if (run / 'screenshots').exists() else 0)
for line in lines:
    if 'Using graphics backend' in line or 'SCENE frames' in line or 'SCENE failed' in line: print('  ', line[-160:])
# The test machine has no account, no Realms and no sound card.
NOISE = ('authlib', 'Realms', 'Services are unavailable', 'OpenAL', 'SoundSystem', 'CompletionException', 'wrapInCompletionException', 'UnknownHost', 'user properties',
         'BlockAttachedEntity')  # Minecraft says this about every item frame that a command creates.
bad = [l for l in lines if ('/ERROR]' in l or '/FATAL]' in l or 'Exception' in l or ('tsukumogami' in l and '/WARN]' in l)) and 'SCENE ' not in l and not any(n in l for n in NOISE)]
print('   errors and our warnings:', len(bad)); [print('     ', l[:260]) for l in bad[:25]]
