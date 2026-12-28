package io.github.brainage04.floodedend;

/**
 * A chunk's record of which structure-reference start positions held a moored End ship, so an
 * island can keep out of that start's chunk without reading a start chunk outside its generation
 * region.
 */
public interface IMooredChunkReferences {
    void floodedend$addMooredReference(long start);

    boolean floodedend$isMooredReference(long start);

    boolean floodedend$referencesChecked();

    void floodedend$setReferencesChecked();

    long[] floodedend$mooredReferences();

    void floodedend$setMooredReferences(long[] starts);

    void floodedend$copyMooredReferences(IMooredChunkReferences source);

    boolean floodedend$hasLegacyFloodWaterAt(int minY, int maxY);

    void floodedend$setLegacyFloodWaterLevels(long[] levels);

    long[] floodedend$legacyFloodWaterLevels();
}
