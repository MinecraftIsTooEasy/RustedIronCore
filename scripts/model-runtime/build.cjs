// Rebuild the checked-in upstream runtimes without changing their algorithms.
const fs = require('node:fs');
const path = require('node:path');
const modulesDir = path.resolve(process.argv[2] || path.join(__dirname, 'node_modules'));
const dependency = name => path.join(modulesDir, name);
const babel = require(dependency('@babel/standalone'));
const root = path.resolve(__dirname, '../..');
const runtime = path.join(root, 'src/main/resources/assets/rusted_iron_core/runtime');
const licenses = path.join(root, 'src/main/resources/META-INF/licenses');
const lower = source => babel.transform(source, {
  presets: [['env', {targets: {ie: '11'}, modules: false}]],
  comments: true, compact: true
}).code + '\n';
const modules = ['three', 'molangjs', 'tinycolor2', 'wintersky'];
const sources = new Map(modules.map(name => {
  const directory = dependency(name);
  const metadata = JSON.parse(fs.readFileSync(path.join(directory, 'package.json'), 'utf8'));
  return [name, fs.readFileSync(path.join(directory, metadata.main), 'utf8')];
}));
fs.mkdirSync(runtime, {recursive: true});
fs.mkdirSync(licenses, {recursive: true});
fs.writeFileSync(path.join(runtime, 'molangjs.cjs'),
  '// MolangJS 1.7.1 by JannisX11 (MIT). Syntax lowered by Babel 7.26.9; parser semantics unchanged.\n'
  + lower(sources.get('molangjs')));
let particles = '/* Blockbench particle runtime: Wintersky 1.4.0, THREE r134, MolangJS 1.7.1, tinycolor2 1.4.2. MIT licenses in META-INF/licenses. Syntax transpiled for Rhino; upstream algorithms retained. */\nvar RICParticleModules = {};\n';
for (const name of modules) {
  particles += '(function(){var module={exports:{}};var exports=module.exports;var require=function(name){return RICParticleModules[name];};\n'
    + sources.get(name) + '\nRICParticleModules[' + JSON.stringify(name) + ']=module.exports;})();\n';
}
fs.writeFileSync(path.join(runtime, 'particles.cjs'), lower(particles));
for (const name of modules) fs.copyFileSync(
  path.join(dependency(name), 'LICENSE'), path.join(licenses, name + '-MIT.txt'));
