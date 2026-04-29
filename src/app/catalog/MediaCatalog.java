package app.catalog;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import app.domain.AudioBook;
import app.domain.Book;
import app.domain.DigitalItem;
import app.domain.EBook;
import app.domain.Magazine;
import app.domain.MediaItem;
import app.domain.PrintedItem;
import app.domain.ResearchPaper;
import app.domain.VideoCourse;

/**
 * Stores all available media item descriptors.
 */
public final class MediaCatalog {
    private static final List<PropertyDefinition> MEDIA_PROPERTIES = List.of(
            PropertyDefinition.of("id", "ID", ValueCodecs.STRING, MediaItem::getId, MediaItem::setId),
            PropertyDefinition.of("title", "Title", ValueCodecs.STRING, MediaItem::getTitle, MediaItem::setTitle),
            PropertyDefinition.of("creator", "Creator", ValueCodecs.STRING, MediaItem::getCreator, MediaItem::setCreator),
            PropertyDefinition.of("year", "Year", ValueCodecs.INTEGER, MediaItem::getYear, MediaItem::setYear)
    );

    private static final List<PropertyDefinition> PRINTED_PROPERTIES = mergeProperties(
            MEDIA_PROPERTIES,
            List.of(
                    PropertyDefinition.of("pageCount", "Page count", ValueCodecs.INTEGER,
                            PrintedItem::getPageCount, PrintedItem::setPageCount),
                    PropertyDefinition.of("hardcover", "Hardcover", ValueCodecs.BOOLEAN,
                            PrintedItem::isHardcover, PrintedItem::setHardcover)
            )
    );

    private static final List<PropertyDefinition> DIGITAL_PROPERTIES = mergeProperties(
            MEDIA_PROPERTIES,
            List.of(
                    PropertyDefinition.of("fileSizeMb", "File size (MB)", ValueCodecs.DOUBLE,
                            DigitalItem::getFileSizeMb, DigitalItem::setFileSizeMb),
                    PropertyDefinition.of("downloadable", "Downloadable", ValueCodecs.BOOLEAN,
                            DigitalItem::isDownloadable, DigitalItem::setDownloadable)
            )
    );

    private final List<ItemDescriptor> descriptors;
    private final Map<String, ItemDescriptor> descriptorsByTypeId;

    /**
     * Creates a registry from a fixed descriptor list.
     *
     * @param descriptors registered descriptors
     */
    private MediaCatalog(List<ItemDescriptor> descriptors) {
        this.descriptors = List.copyOf(descriptors);
        this.descriptorsByTypeId = buildTypeIndex(descriptors);
    }

    /**
     * Creates an empty builder that can accept built-in and plugin descriptors.
     *
     * @return new catalog builder
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Creates the default registry used by the application.
     *
     * @return configured media catalog
     */
    public static MediaCatalog createDefault() {
        Builder builder = builder();
        registerDefaultDescriptors(builder);
        return builder.build();
    }

    /**
     * Registers all built-in application types in the provided builder.
     *
     * @param builder target catalog builder
     */
    public static void registerDefaultDescriptors(Builder builder) {
        Objects.requireNonNull(builder, "builder must not be null.");
        builder.addDescriptor(createBookDescriptor());
        builder.addDescriptor(createMagazineDescriptor());
        builder.addDescriptor(createEBookDescriptor());
        builder.addDescriptor(createAudioBookDescriptor());
        builder.addDescriptor(createResearchPaperDescriptor());
        builder.addDescriptor(createVideoCourseDescriptor());
    }

    /**
     * Returns the reusable property list shared by all media items.
     *
     * @return immutable media property list
     */
    public static List<PropertyDefinition> mediaProperties() {
        return MEDIA_PROPERTIES;
    }

    /**
     * Returns the reusable property list shared by printed item plugins.
     *
     * @return immutable printed-item property list
     */
    public static List<PropertyDefinition> printedProperties() {
        return PRINTED_PROPERTIES;
    }

    /**
     * Returns the reusable property list shared by digital item plugins.
     *
     * @return immutable digital-item property list
     */
    public static List<PropertyDefinition> digitalProperties() {
        return DIGITAL_PROPERTIES;
    }

    /**
     * Creates a new list that contains inherited properties followed by new ones.
     *
     * @param base base properties
     * @param extra new properties
     * @return merged property list
     */
    public static List<PropertyDefinition> mergeProperties(
            List<PropertyDefinition> base,
            List<PropertyDefinition> extra
    ) {
        List<PropertyDefinition> result = new ArrayList<>(base);
        result.addAll(extra);
        return List.copyOf(result);
    }

    /**
     * Returns the registered descriptors in menu order.
     *
     * @return descriptor list
     */
    public List<ItemDescriptor> descriptors() {
        return descriptors;
    }

    /**
     * Resolves the descriptor of one concrete item instance.
     *
     * @param item source item
     * @return matching descriptor
     */
    public ItemDescriptor descriptorOf(MediaItem item) {
        return require(item.typeId());
    }

    /**
     * Resolves a descriptor by its type identifier.
     *
     * @param typeId registered type identifier
     * @return matching descriptor
     */
    public ItemDescriptor require(String typeId) {
        ItemDescriptor descriptor = descriptorsByTypeId.get(typeId);
        if (descriptor == null) {
            throw new IllegalArgumentException("Unknown item type: " + typeId);
        }
        return descriptor;
    }

    /**
     * Creates the built-in descriptor of the {@link Book} type.
     *
     * @return configured book descriptor
     */
    private static ItemDescriptor createBookDescriptor() {
        return new ItemDescriptor(
                "book",
                "Book",
                Book::new,
                mergeProperties(
                        PRINTED_PROPERTIES,
                        List.of(
                                PropertyDefinition.of("genre", "Genre", ValueCodecs.STRING,
                                        Book::getGenre, Book::setGenre),
                                PropertyDefinition.of("isbn", "ISBN", ValueCodecs.STRING,
                                        Book::getIsbn, Book::setIsbn)
                        )
                )
        );
    }

    /**
     * Creates the built-in descriptor of the {@link Magazine} type.
     *
     * @return configured magazine descriptor
     */
    private static ItemDescriptor createMagazineDescriptor() {
        return new ItemDescriptor(
                "magazine",
                "Magazine",
                Magazine::new,
                mergeProperties(
                        PRINTED_PROPERTIES,
                        List.of(
                                PropertyDefinition.of("issueNumber", "Issue number", ValueCodecs.INTEGER,
                                        Magazine::getIssueNumber, Magazine::setIssueNumber),
                                PropertyDefinition.of("monthly", "Monthly", ValueCodecs.BOOLEAN,
                                        Magazine::isMonthly, Magazine::setMonthly)
                        )
                )
        );
    }

    /**
     * Creates the built-in descriptor of the {@link EBook} type.
     *
     * @return configured e-book descriptor
     */
    private static ItemDescriptor createEBookDescriptor() {
        return new ItemDescriptor(
                "ebook",
                "E-Book",
                EBook::new,
                mergeProperties(
                        DIGITAL_PROPERTIES,
                        List.of(
                                PropertyDefinition.of("format", "Format", ValueCodecs.STRING,
                                        EBook::getFormat, EBook::setFormat),
                                PropertyDefinition.of("drmProtected", "DRM protected", ValueCodecs.BOOLEAN,
                                        EBook::isDrmProtected, EBook::setDrmProtected)
                        )
                )
        );
    }

    /**
     * Creates the built-in descriptor of the {@link AudioBook} type.
     *
     * @return configured audio-book descriptor
     */
    private static ItemDescriptor createAudioBookDescriptor() {
        return new ItemDescriptor(
                "audiobook",
                "Audio Book",
                AudioBook::new,
                mergeProperties(
                        DIGITAL_PROPERTIES,
                        List.of(
                                PropertyDefinition.of("durationMinutes", "Duration (minutes)", ValueCodecs.INTEGER,
                                        AudioBook::getDurationMinutes, AudioBook::setDurationMinutes),
                                PropertyDefinition.of("narrator", "Narrator", ValueCodecs.STRING,
                                        AudioBook::getNarrator, AudioBook::setNarrator)
                        )
                )
        );
    }

    /**
     * Creates the built-in descriptor of the {@link ResearchPaper} type.
     *
     * @return configured research-paper descriptor
     */
    private static ItemDescriptor createResearchPaperDescriptor() {
        return new ItemDescriptor(
                "researchPaper",
                "Research Paper",
                ResearchPaper::new,
                mergeProperties(
                        PRINTED_PROPERTIES,
                        List.of(
                                PropertyDefinition.of("conference", "Conference", ValueCodecs.STRING,
                                        ResearchPaper::getConference, ResearchPaper::setConference),
                                PropertyDefinition.of("peerReviewed", "Peer reviewed", ValueCodecs.BOOLEAN,
                                        ResearchPaper::isPeerReviewed, ResearchPaper::setPeerReviewed)
                        )
                )
        );
    }

    /**
     * Creates the built-in descriptor of the {@link VideoCourse} type.
     *
     * @return configured video-course descriptor
     */
    private static ItemDescriptor createVideoCourseDescriptor() {
        return new ItemDescriptor(
                "videoCourse",
                "Video Course",
                VideoCourse::new,
                mergeProperties(
                        DIGITAL_PROPERTIES,
                        List.of(
                                PropertyDefinition.of("platform", "Platform", ValueCodecs.STRING,
                                        VideoCourse::getPlatform, VideoCourse::setPlatform),
                                PropertyDefinition.of("lessonCount", "Lesson count", ValueCodecs.INTEGER,
                                        VideoCourse::getLessonCount, VideoCourse::setLessonCount)
                        )
                )
        );
    }

    /**
     * Builds a fast lookup table keyed by type identifier.
     *
     * @param descriptors descriptor list
     * @return indexed descriptor map
     */
    private static Map<String, ItemDescriptor> buildTypeIndex(List<ItemDescriptor> descriptors) {
        Map<String, ItemDescriptor> result = new LinkedHashMap<>();
        for (ItemDescriptor descriptor : descriptors) {
            result.put(descriptor.typeId(), descriptor);
        }
        return Map.copyOf(result);
    }

    /**
     * Builds one validated catalog instance step by step.
     */
    public static final class Builder {
        private final List<ItemDescriptor> descriptors = new ArrayList<>();
        private final Map<String, ItemDescriptor> descriptorsByTypeId = new LinkedHashMap<>();

        /**
         * Registers one descriptor in insertion order.
         *
         * @param descriptor descriptor to register
         * @return same builder instance
         */
        public Builder addDescriptor(ItemDescriptor descriptor) {
            ItemDescriptor safeDescriptor = Objects.requireNonNull(descriptor, "descriptor must not be null.");
            if (descriptorsByTypeId.containsKey(safeDescriptor.typeId())) {
                throw new IllegalArgumentException("Duplicate item typeId: " + safeDescriptor.typeId());
            }

            validateProperties(safeDescriptor);
            descriptors.add(safeDescriptor);
            descriptorsByTypeId.put(safeDescriptor.typeId(), safeDescriptor);
            return this;
        }

        /**
         * Registers several descriptors in insertion order.
         *
         * @param descriptors descriptors to register
         * @return same builder instance
         */
        public Builder addDescriptors(List<ItemDescriptor> descriptors) {
            Objects.requireNonNull(descriptors, "descriptors must not be null.");
            for (ItemDescriptor descriptor : descriptors) {
                addDescriptor(descriptor);
            }
            return this;
        }

        /**
         * Creates the immutable catalog from all registered descriptors.
         *
         * @return configured media catalog
         */
        public MediaCatalog build() {
            return new MediaCatalog(descriptors);
        }

        /**
         * Verifies that one descriptor does not contain duplicate serialized fields.
         *
         * @param descriptor descriptor to validate
         */
        private void validateProperties(ItemDescriptor descriptor) {
            Map<String, PropertyDefinition> propertiesByFieldName = new LinkedHashMap<>();
            for (PropertyDefinition property : descriptor.properties()) {
                PropertyDefinition previous = propertiesByFieldName.put(property.fieldName(), property);
                if (previous != null) {
                    throw new IllegalArgumentException(
                            "Duplicate field '" + property.fieldName() + "' in descriptor '" + descriptor.typeId() + "'."
                    );
                }
            }
        }
    }
}
