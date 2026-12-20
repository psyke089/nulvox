"use strict";

// Transfer little-endian records of nine float coordinates and one RGB value.
// Never put model text in HTML or executable JavaScript.
function sendParts(result, sink) {
    if (!result.success) throw Error();
    const block = new ArrayBuffer(40 * 768);
    const floats = new Float32Array(block);
    const words = new Uint32Array(block);
    let used = 0;
    function flush() {
        if (!used) return;
        const bytes = new Uint8Array(block, 0, used * 4);
        if (!sink.triangles(btoa(String.fromCharCode(...bytes)))) throw Error();
        used = 0;
    }
    function rgb(color) {
        if (!color) return -1;
        return color.reduce((n, c) => (n << 8) | Math.round(255 * Math.max(0, Math.min(1, c))), 0);
    }
    function visit(node, path) {
        if (node.name) path = path.concat(node.name);
        for (const index of node.meshes) {
            const mesh = result.meshes[index];
            const name = mesh.name && mesh.name !== path[path.length - 1]
                ? path.concat(mesh.name) : path;
            sink.part(name.join(" / "));
            const positions = mesh.attributes.position.array;
            const indices = mesh.index.array;
            const base = rgb(mesh.color);
            for (const face of mesh.brep_faces) {
                const color = face.color ? rgb(face.color) : base;
                for (let t = face.first; t <= face.last; ++t) {
                    for (let i = 0; i < 3; ++i) {
                        const offset = indices[t*3+i] * 3;
                        for (let j = 0; j < 3; ++j) floats[used++] = positions[offset+j];
                    }
                    words[used++] = color;
                    if (used === words.length) flush();
                }
            }
            flush();
        }
        for (const child of node.children) visit(child, path);
    }
    visit(result.root, []);
}

async function run() {
    try {
        const occt = await occtimportjs();
        const data = await (await fetch("input", {cache: "no-store"})).arrayBuffer();
        sendParts(occt.ReadStepFile(new Uint8Array(data), null), Nulvox);
        Nulvox.finish(true);
    } catch (error) {
        Nulvox.finish(false);
    }
}
run();
