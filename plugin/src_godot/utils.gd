extends RefCounted
class_name GodotScrcpy_Utils

static func load_relative(script: Script, relative_path: String) -> Resource:
	var script_dir := script.resource_path.get_base_dir()
	return load(script_dir.path_join(relative_path))

static func get_relative_position(size: Vector2, local_pos: Vector2) -> Vector2:
	var uv := Vector2(local_pos.x / size.x, local_pos.y / size.y)
	uv.x = clampf(uv.x, 0.0, 1.0)
	uv.y = clampf(uv.y, 0.0, 1.0)
	return uv
