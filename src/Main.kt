
// implementations of interfaces for testing

data class SimpleType(val name: String) : PhpType {
    override fun toString() = name
}

data class UnionType(val types: List<PhpType>) : PhpType {
    override fun toString() = types.joinToString("|")
}

data class SimpleDocTag(private val value: String) : DocTag {
    override fun getValue() = value
}

data class SimpleDocBlock(private val tags: Map<String, List<DocTag>>) : PhpDocBlock {
    override fun getTagsByName(tagName: String) = tags[tagName] ?: emptyList()
}

data class SimplePhpVariable(
    private val name: String,
    private val docBlock: PhpDocBlock?
) : PhpVariable {
    override fun getName() = name
    override fun getDocBlock() = docBlock
}

// core logic

fun inferTypeFromDoc(variable: PhpVariable): PhpType {
    val docBlock = variable.getDocBlock()
        ?: return TypeFactory.createType("mixed")

    val tags = docBlock.getTagsByName("var")
    if (tags.isEmpty()) return TypeFactory.createType("mixed")

    val variableName = variable.getName()

    val matchingTag = tags.firstOrNull { tag ->
        val parts = tag.getValue().trim().split("\\s+".toRegex())
        val tagVariable = parts.firstOrNull { it.startsWith("$") }
        if (tagVariable != null) tagVariable == variableName else true
    } ?: return TypeFactory.createType("mixed")

    val typePart = matchingTag.getValue().trim().split("\\s+".toRegex())[0]

    return if (typePart.contains("|")) {
        val types = typePart.split("|").map { TypeFactory.createType(it.trim()) }
        TypeFactory.createUnionType(types)
    } else {
        TypeFactory.createType(typePart)
    }
}

// tests

fun main() {
    fun makeVar(name: String, vararg tags: String): PhpVariable {
        val docBlock = SimpleDocBlock(mapOf("var" to tags.map { SimpleDocTag(it) }))
        return SimplePhpVariable(name, docBlock)
    }

    assert(inferTypeFromDoc(makeVar("\$user", "User")).toString() == "User")

    // Union type
    assert(inferTypeFromDoc(makeVar("\$id", "string|int")).toString() == "string|int")

    // Named tag match
    assert(inferTypeFromDoc(makeVar("\$log", "Logger \$log")).toString() == "Logger")

    // Name mismatch → mixed
    assert(inferTypeFromDoc(makeVar("\$guest", "Admin \$adm")).toString() == "mixed")

    // Multiple tags, pick correct one
    assert(inferTypeFromDoc(makeVar("\$name", "int \$id", "string \$name")).toString() == "string")

    // No docblock → mixed
    assert(inferTypeFromDoc(SimplePhpVariable("\$x", null)).toString() == "mixed")

    println("All tests passed!")
}