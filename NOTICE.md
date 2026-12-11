# License and third-party notices

This project is released under **AGPL-3.0** (see [LICENSE](LICENSE)). You may
use, modify and redistribute it, including commercially, provided that you:

1. keep the license and copyright notices;
2. provide the corresponding source (or a written offer);
3. mark modified versions as modified;
4. add no further restrictions.

## Network clause (AGPL section 13)

The panel is itself a network service. Anyone who deploys it for other people to
use must offer those users the corresponding source - a footer link is enough,
and the panel already shows one.

## Upstream projects (licenses checked 2026-12-11)

| Project | Repository | License |
|---|---|---|
| GT5 Unofficial | github.com/GTNewHorizons/GT5-Unofficial | LGPL-3.0 |
| Twist Space Technology | github.com/Nxer/Twist-Space-Technology-Mod | GPL-3.0 |
| Programmable Hatches | github.com/reobf/Programmable-Hatches-Mod | MIT |
| GT Steam Reborn | github.com/MIAOKATZE/GT-Steam-Reborn | AGPL-3.0 |
| GT Not Leisure | github.com/GTNotLeisure/GT-Not-Leisure | GPL-3.0 |
| UniMixins | runtime dependency | see upstream |

LGPL-3.0, GPL-3.0 and AGPL-3.0 works can be combined into an AGPL-3.0 work, and
MIT is compatible, so releasing this project under AGPL-3.0 together with those
projects' textures is compliant as long as attribution is kept and the source is
published.

## Textures

The texture pack (`gtnhdash-textures-*.jar`) contains machine icons extracted
from the mods above. It is not committed to the git repository (to keep the
source tree free of third-party art) but is attached to the release and is
distributed under AGPL-3.0 together with this project, with the attribution
table above.

The panel reads textures directly from the installed mods at runtime, so a build
from this repository works without any bundled artwork.

## Not included

No Minecraft, Forge or GregTech code is bundled. The example alert sound
(`InterruptOne.ogg`) comes from IC2 and is not distributed here.
