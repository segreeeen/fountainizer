package at.felixb.fountainizer.parser;

import at.felixb.fountainizer.core.api.types.HeadingType;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.Map;

public class SceneMetaData {
	private final Map<HeadingType, LinkedList<SceneDescription>> scenes = new HashMap<>();

	private int totalScenes = 0;

	private SceneDescription currentSceneDescription;

	public SceneMetaData() {
		this.currentSceneDescription = new SceneDescription(0, 0, 0, HeadingType.CUSTOM, new ParserLine(null));
	}

	void inc(ParserLine l) {
		this.totalScenes++;
		HeadingType type = l.getHeadingType();
		if (this.scenes.containsKey(type)) {
			LinkedList<SceneDescription> list = this.scenes.get(type);
			this.currentSceneDescription.setSceneEnd(l.getLineNr() - 1);
			this.currentSceneDescription = new SceneDescription(l.getLineNr(), list.size() + 1, this.totalScenes, l.getHeadingType(), l);
			list.add(this.currentSceneDescription);
		} else {
			LinkedList<SceneDescription> list = new LinkedList<>();
			this.currentSceneDescription.setSceneEnd(l.getLineNr() - 1);
			this.currentSceneDescription = new SceneDescription(l.getLineNr(), 1, this.totalScenes, l.getHeadingType(), l);
			list.add(this.currentSceneDescription);
			this.scenes.put(l.getHeadingType(), list);
		}
	}

	/** Ends the current (last) scene; before, only a following heading ended a scene. */
	void endLastScene(int lastLineNr) {
		if (this.totalScenes > 0) {
			this.currentSceneDescription.setSceneEnd(lastLineNr);
		}
	}

	/** All scenes in script order. */
	java.util.List<SceneDescription> getScenes() {
		return this.scenes.values().stream().flatMap(java.util.List::stream).sorted().toList();
	}

	SceneDescription getCurrentScene() {
		return this.currentSceneDescription;
	}

	int getTotalScenes() {
		return this.totalScenes;
	}
}
