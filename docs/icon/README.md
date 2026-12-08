# FloodedEnd icon

## The icon

`docs/icon/icon.png` is the current icon. Its SHA-256 is `0f797da0515c205c5ddf8394dc60ffa2904dc6eb0c4e5afdf956f3d8229e8396`.

## Making the icon

The icon is a Pillow crop of the shipped capture frame. Its regeneration reads only crop-icon.py and source-frame/cine-03-stern-on.png. The committed output scene or metadata is kept when the render writes one. Files for rejected candidates, earlier icons, capture harnesses, verification runs and duplicate round-3 copies were removed because this render does not read them.

## Regenerating

```sh
cd docs/icon/provenance && python3 crop-icon.py source-frame/cine-03-stern-on.png ../../icon.out.png
```

Compare the regenerated pixels with the committed icon. Blender renders in this repository were run headless on CPU.
