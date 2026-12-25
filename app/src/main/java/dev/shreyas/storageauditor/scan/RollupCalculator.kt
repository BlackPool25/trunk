package dev.shreyas.storageauditor.scan

object RollupCalculator {
    data class Input(val id: Long, val parentId: Long?, val ownAlloc: Long, val directFileCount: Int)
    data class Output(val alloc: Long, val fileCount: Int, val childDirCount: Int)

    fun compute(folders: List<Input>): Map<Long, Output> {
        val byId = folders.associateBy { it.id }
        val childrenByParent = folders.groupBy { it.parentId }
        val result = HashMap<Long, Output>(folders.size)
        val visiting = HashSet<Long>()

        fun calculate(id: Long): Output {
            result[id]?.let { return it }
            val node = byId[id] ?: return Output(0L, 0, 0)
            if (!visiting.add(id)) return Output(node.ownAlloc, node.directFileCount, 0)
            val children = childrenByParent[id].orEmpty().filter { it.id != id }
            var alloc = node.ownAlloc
            var fileCount = node.directFileCount
            for (child in children) {
                val childOutput = calculate(child.id)
                alloc += childOutput.alloc
                fileCount += childOutput.fileCount
            }
            visiting.remove(id)
            return Output(alloc, fileCount, children.size).also { result[id] = it }
        }

        for (folder in folders) calculate(folder.id)
        return result
    }
}
