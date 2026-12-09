{
  "schemaVersion": 1,
  "id": "carpetpossession",
  "version": "${version}",
  "name": "Carpet Possession",
  "description": "Possess Carpet Mod fake players (/player) and drive them with your own keyboard and mouse.",
  "authors": ["You"],
  "license": "MIT",
  "environment": "*",
  "entrypoints": {
    "main": ["com.carpetpossession.CarpetPossession"],
    "client": ["com.carpetpossession.client.CarpetPossessionClient"]
  },
  "depends": {
    "fabricloader": ">=0.19.3",
    "minecraft": "~26.2",
    "java": ">=25",
    "fabric-api": "*",
    "carpet": "*"
  }
}
