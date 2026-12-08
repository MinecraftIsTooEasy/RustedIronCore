The model runtime includes the actual upstream implementations, syntax-transpiled with Babel 7.26.9 for Rhino:

| Component | Version | Source | License |
| --- | --- | --- | --- |
| MolangJS | 1.7.1 | https://github.com/JannisX11/MolangJS | MIT |
| Wintersky | 1.4.0 | https://github.com/JannisX11/Wintersky | MIT |
| THREE | 0.134.0 | https://github.com/mrdoob/three/tree/r134 | MIT |
| tinycolor2 | 1.4.2 | https://github.com/bgrins/TinyColor | MIT |
| Rhino | 1.8.1 | https://github.com/mozilla/rhino/tree/Rhino1_8_1_Release | MPL 2.0 and included third-party notices |

License texts are included in `META-INF/licenses/`. Rhino is bundled unmodified; its corresponding source is available at the release link above and as `org.mozilla:rhino:1.8.1:sources` from Maven Central. Version 1.8.1 includes the upstream fix for [CVE-2025-66453](https://github.com/advisories/GHSA-3w8q-xq97-5j7x).

To reproduce the JavaScript bundles, run `npm ci` and `npm run build` in `scripts/model-runtime/`. The `particle_bridge.js` resource is RIC's host integration; particle simulation, Molang parsing, curves, events, and mesh construction remain upstream code. No browser or external Node.js installation is needed at game runtime.
