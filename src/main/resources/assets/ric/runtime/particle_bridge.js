/* Host integration only. Simulation, curves, events and camera-facing transforms belong to upstream Wintersky. */
var RICParticleHost;
var Image = function () {};
Object.defineProperty(Image.prototype, 'src', {
    get: function () { return this._src; },
    set: function (source) {
        this._src = source;
        var size = RICParticleHost.imageSize(source);
        this.width = size[0]; this.height = size[1];
        if (this.onload) this.onload();
    }
});
var console = {
    warn: function (value) { RICParticleHost.log(String(value)); },
    error: function (value) { RICParticleHost.log(String(value)); },
    log: function (value) { RICParticleHost.log(String(value)); }
};

function RICParticleWorld(host) {
    RICParticleHost = host;
    var THREE = RICParticleModules.three, Wintersky = RICParticleModules.wintersky;
    var scene = new Wintersky.Scene({
        tick_rate: 30,
        fetchTexture: function (config) { return config.particle_texture_path || undefined; },
        fetchParticleFile: function (id) { return JSON.parse(host.effect(id)); }
    });
    var emitters = {}, nextId = 1, remainder = 0;
    var camera = new THREE.PerspectiveCamera();

    function bindQueries(emitter) {
        if (emitter.ricBoundQueries) return;
        emitter.ricBoundQueries = true;
        var oldHandler = emitter.Molang.variableHandler;
        emitter.Molang.variableHandler = function (name, variables, args) {
            var own = oldHandler(name, variables, args);
            return own === undefined || own === false ? host.query(name, args || []) : own;
        };
        emitter.on('play_sound', function (event) {
            var position = new THREE.Vector3();
            (event.particle ? event.particle.mesh : emitter.getActiveSpace()).getWorldPosition(position);
            host.sound(event.sound_effect.event_name, position.x, position.y, position.z);
        });
        emitter.on('play_child_particle', function (event) {
            if (event.child_emitter) bindQueries(event.child_emitter);
        });
    }

    var originalStart = Wintersky.Emitter.prototype.start;
    Wintersky.Emitter.prototype.start = function () {
        bindQueries(this);
        return originalStart.apply(this, arguments);
    };

    this.start = function (json, locator, matrix, script) {
        var emitter = new Wintersky.Emitter(scene, JSON.parse(json), {parent_mode: locator ? 'locator' : 'entity'});
        var parent = new THREE.Object3D();
        parent.matrixAutoUpdate = false;
        parent.matrix.fromArray(matrix);
        scene.space.add(parent);
        parent.add(emitter.local_space);
        parent.updateMatrixWorld(true);
        bindQueries(emitter);
        emitter.pre_effect_expression = script;
        emitter.start();
        var id = nextId++;
        emitters[id] = {emitter: emitter, parent: parent};
        return id;
    };
    this.transform = function (id, matrix) {
        var entry = emitters[id];
        if (entry) { entry.parent.matrix.fromArray(matrix); entry.parent.updateMatrixWorld(true); }
    };
    this.stop = function (id, clear) {
        var entry = emitters[id];
        if (!entry) return;
        entry.emitter.stop(clear);
        if (clear) { entry.emitter.delete(); scene.space.remove(entry.parent); delete emitters[id]; }
    };
    this.advance = function (seconds) {
        remainder += seconds;
        while (remainder + 1e-10 >= 1 / 30) {
            scene.emitters.slice().forEach(function (emitter) { if (!emitter.parent_emitter) emitter.tick(false); });
            remainder -= 1 / 30;
        }
    };
    this.frame = function (x, y, z, yaw, pitch) {
        camera.position.set(x, y, z);
        camera.rotation.set(pitch, yaw, 0, 'YXZ');
        camera.updateMatrixWorld(true);
        scene.space.updateMatrixWorld(true);
        scene.updateFacingRotation(camera);
        scene.space.updateMatrixWorld(true);
        var result = [];
        scene.emitters.forEach(function (emitter) {
            emitter.particles.forEach(function (particle) {
                var mesh = particle.mesh, attributes = mesh.geometry.attributes;
                var indices = mesh.geometry.index.array, vertices = [];
                for (var i = 0; i < indices.length; i++) {
                    var index = indices[i];
                    var position = new THREE.Vector3().fromBufferAttribute(attributes.position, index).applyMatrix4(mesh.matrixWorld);
                    vertices.push(position.x, position.y, position.z,
                        attributes.uv.getX(index), attributes.uv.getY(index),
                        attributes.clr.getX(index), attributes.clr.getY(index), attributes.clr.getZ(index), attributes.clr.getW(index));
                }
                result.push({texture: emitter.config.texture.image.src,
                    material: emitter.material.uniforms.materialType.value, vertices: vertices});
            });
        });
        return JSON.stringify(result);
    };
    this.count = function () { return scene.emitters.reduce(function (sum, emitter) { return sum + emitter.particles.length; }, 0); };
    this.clear = function () { scene.emitters.slice().forEach(function (emitter) { emitter.delete(); }); emitters = {}; };
}
