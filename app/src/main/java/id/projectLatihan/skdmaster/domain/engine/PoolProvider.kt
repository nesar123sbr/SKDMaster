package id.projectLatihan.skdmaster.domain.engine

interface PoolProvider {
    fun getPool(name: String): List<String>
}

class MapPoolProvider(
    private val pools: Map<String, List<String>>,
) : PoolProvider {
    override fun getPool(name: String): List<String> = pools[name].orEmpty()
}
