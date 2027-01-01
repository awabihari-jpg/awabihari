"""Builds app/src/main/assets/voice/ge2e.onnx from the Resemblyzer voice encoder (Apache-2.0).

    pip download --no-deps resemblyzer && unzip Resemblyzer-*.whl
    python ge2e_to_onnx.py resemblyzer/pretrained.pt mean.npy ge2e.onnx

mean.npy is the average embedding of many unrelated people; subtracting it pulls strangers apart.
"""
import collections, io, pickle, struct, sys
import numpy as np
import onnx
from onnx import TensorProto, helper, numpy_helper

TYPES = {"FloatStorage": np.float32, "LongStorage": np.int64, "DoubleStorage": np.float64}


class Weights(pickle.Unpickler):
    """Reads tensors only; anything else in the file is refused, so a tampered file cannot run code."""

    def find_class(self, module, name):
        if (module, name) == ("collections", "OrderedDict"):
            return collections.OrderedDict
        if (module, name) == ("torch._utils", "_rebuild_tensor_v2"):
            return lambda storage, offset, size, stride, *_: ("tensor", storage, offset, size, stride)
        if module == "torch" and name in TYPES:
            return name
        raise pickle.UnpicklingError(f"refused {module}.{name}")

    def persistent_load(self, pid):
        return pid


def load(path):
    f = open(path, "rb")
    for _ in range(3):
        Weights(f).load()
    saved, keys = Weights(f).load(), Weights(f).load()
    kinds = {}

    def walk(x):
        if isinstance(x, tuple) and x and x[0] == "tensor":
            kinds[x[1][2]] = x[1][1]
        elif isinstance(x, dict):
            [walk(v) for v in x.values()]
        elif isinstance(x, (list, tuple)):
            [walk(v) for v in x]

    walk(saved)
    data = {}
    for k in keys:
        n = struct.unpack("<q", f.read(8))[0]
        t = np.dtype(TYPES[kinds[k]])
        data[k] = np.frombuffer(f.read(n * t.itemsize), t)
    out = {}
    for name, v in saved["model_state"].items():
        _, storage, offset, size, stride = v
        a = data[storage[2]]
        out[name] = np.lib.stride_tricks.as_strided(a[offset:], size, [s * a.itemsize for s in stride]).copy()
    return out


def main(pt, mean, dest):
    w = load(pt)
    init, nodes = [], []

    def const(name, a):
        init.append(numpy_helper.from_array(a, name))
        return name

    nodes.append(helper.make_node("Transpose", ["mel"], ["x0"], perm=[1, 0, 2]))
    order = lambda a: np.concatenate([a[0:256], a[768:1024], a[256:512], a[512:768]])  # torch i,f,c,o -> onnx i,o,f,c
    for l in range(3):
        bias = np.concatenate([order(w[f"lstm.bias_ih_l{l}"]), order(w[f"lstm.bias_hh_l{l}"])])
        nodes.append(helper.make_node("LSTM", [
            f"x{l}", const(f"W{l}", order(w[f"lstm.weight_ih_l{l}"])[None]), const(f"R{l}", order(w[f"lstm.weight_hh_l{l}"])[None]), const(f"B{l}", bias[None]),
        ], [f"y{l}", f"h{l}"], hidden_size=256))
        nodes.append(helper.make_node("Squeeze", [f"y{l}", const(f"one{l}", np.array([1], np.int64))], [f"x{l + 1}"]))
    nodes += [
        helper.make_node("Squeeze", ["h2", const("zero", np.array([0], np.int64))], ["last"]),
        helper.make_node("Gemm", ["last", const("L", w["linear.weight"]), const("Lb", w["linear.bias"])], ["lin"], transB=1),
        helper.make_node("Relu", ["lin"], ["rel"]),
        helper.make_node("LpNormalization", ["rel"], ["n1"], axis=1, p=2),
        helper.make_node("Sub", ["n1", const("mean", np.load(mean).astype(np.float32)[None])], ["c"]),
        helper.make_node("LpNormalization", ["c"], ["voice"], axis=1, p=2),
    ]
    g = helper.make_graph(nodes, "ge2e", [helper.make_tensor_value_info("mel", TensorProto.FLOAT, [1, "frames", 40])], [helper.make_tensor_value_info("voice", TensorProto.FLOAT, [1, 256])], init)
    m = helper.make_model(g, opset_imports=[helper.make_opsetid("", 17)], ir_version=8)
    onnx.checker.check_model(m)
    onnx.save(m, dest)


if __name__ == "__main__":
    main(*sys.argv[1:])
