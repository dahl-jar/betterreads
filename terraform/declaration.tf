locals {
  environments = ["shared", "dev", "production"]
  kinds        = ["secret", "setting"]
  name_pattern = "^[A-Z][A-Z0-9_]*$"
  workloads    = ["app", "postgres", "meilisearch", "minio", "minio-provision", "postgres-exporter", "postgres-backup", "go-auth"]
}

variable "declaration" {
  type = list(object({
    name         = string
    kind         = string
    environments = list(string)
    readers = optional(map(object({
      name         = string
      environments = list(string)
    })), {})
  }))

  default = [
    { name = "CLAUDE_CODE_OAUTH_TOKEN", kind = "secret", environments = ["dev", "production"], readers = { app = { name = "CLAUDE_CODE_OAUTH_TOKEN", environments = ["dev", "production"] } } },
    { name = "DB_APP_PASSWORD", kind = "secret", environments = ["dev", "production"], readers = { app = { name = "DB_APP_PASSWORD", environments = ["dev", "production"] }, "go-auth" = { name = "DB_APP_PASSWORD", environments = ["dev", "production"] } } },
    { name = "DB_PASSWORD", kind = "secret", environments = ["dev", "production"], readers = {
      app                 = { name = "DB_PASSWORD", environments = ["dev", "production"] }
      postgres            = { name = "POSTGRES_PASSWORD", environments = ["dev", "production"] }
      "postgres-exporter" = { name = "DB_PASSWORD", environments = ["production"] }
      "postgres-backup"   = { name = "PGPASSWORD", environments = ["production"] }
    } },
    { name = "GOOGLE_BOOKS_API_KEY", kind = "secret", environments = ["dev", "production"], readers = { app = { name = "GOOGLE_BOOKS_API_KEY", environments = ["dev", "production"] } } },
    { name = "HARDCOVER_BEARER_TOKEN", kind = "secret", environments = ["dev", "production"], readers = { app = { name = "HARDCOVER_BEARER_TOKEN", environments = ["dev", "production"] } } },
    { name = "JWT_SECRET", kind = "secret", environments = ["dev", "production"], readers = { app = { name = "JWT_SECRET", environments = ["dev", "production"] }, "go-auth" = { name = "JWT_SECRET", environments = ["dev", "production"] } } },
    { name = "MEILI_MASTER_KEY", kind = "secret", environments = ["dev", "production"], readers = { app = { name = "MEILI_MASTER_KEY", environments = ["dev", "production"] }, meilisearch = { name = "MEILI_MASTER_KEY", environments = ["dev", "production"] } } },
    { name = "RESEND_API_KEY", kind = "secret", environments = ["dev", "production"], readers = { app = { name = "RESEND_API_KEY", environments = ["dev", "production"] }, "go-auth" = { name = "RESEND_API_KEY", environments = ["dev", "production"] } } },
    { name = "TOKEN_SEAL_KEY", kind = "secret", environments = ["dev", "production"], readers = { "go-auth" = { name = "TOKEN_SEAL_KEY", environments = ["dev", "production"] } } },
    { name = "MINIO_ACCESS_KEY", kind = "secret", environments = ["dev", "production"], readers = { app = { name = "MINIO_ACCESS_KEY", environments = ["dev", "production"] }, "minio-provision" = { name = "APP_ACCESS_KEY", environments = ["dev", "production"] } } },
    { name = "MINIO_SECRET_KEY", kind = "secret", environments = ["dev", "production"], readers = { app = { name = "MINIO_SECRET_KEY", environments = ["dev", "production"] }, "minio-provision" = { name = "APP_SECRET_KEY", environments = ["dev", "production"] } } },
    { name = "MINIO_ROOT_USER", kind = "secret", environments = ["dev", "production"], readers = { minio = { name = "MINIO_ROOT_USER", environments = ["dev", "production"] }, "minio-provision" = { name = "MINIO_ROOT_USER", environments = ["dev", "production"] } } },
    { name = "MINIO_ROOT_PASSWORD", kind = "secret", environments = ["dev", "production"], readers = { minio = { name = "MINIO_ROOT_PASSWORD", environments = ["dev", "production"] }, "minio-provision" = { name = "MINIO_ROOT_PASSWORD", environments = ["dev", "production"] } } },
    { name = "POSTGRES_DB", kind = "secret", environments = ["dev", "production"], readers = { postgres = { name = "POSTGRES_DB", environments = ["dev", "production"] } } },
    { name = "POSTGRES_USER", kind = "secret", environments = ["dev", "production"], readers = { postgres = { name = "POSTGRES_USER", environments = ["dev", "production"] } } },
    { name = "BACKUP_GPG_PASSPHRASE", kind = "secret", environments = ["production"], readers = { "postgres-backup" = { name = "BACKUP_GPG_PASSPHRASE", environments = ["production"] } } },
  ]

  validation {
    condition     = alltrue([for v in var.declaration : contains(local.kinds, v.kind)])
    error_message = "${join(", ", [for v in var.declaration : v.name if !contains(local.kinds, v.kind)])} have a kind other than secret or setting"
  }

  validation {
    condition     = alltrue([for v in var.declaration : length(v.environments) > 0 && length(setsubtract(v.environments, local.environments)) == 0 && length(distinct(v.environments)) == length(v.environments)])
    error_message = "${join(", ", [for v in var.declaration : v.name if length(v.environments) == 0 || length(setsubtract(v.environments, local.environments)) > 0 || length(distinct(v.environments)) != length(v.environments)])} name an environment other than shared, dev or production, no environment, or an environment twice"
  }

  validation {
    condition     = alltrue([for v in var.declaration : !contains(v.environments, "shared") || length(v.environments) == 1])
    error_message = "${join(", ", [for v in var.declaration : v.name if contains(v.environments, "shared") && length(v.environments) > 1])} name shared together with another environment"
  }

  validation {
    condition     = alltrue([for v in var.declaration : v.kind != "secret" || length(v.readers) > 0])
    error_message = "${join(", ", [for v in var.declaration : v.name if v.kind == "secret" && length(v.readers) == 0])} are secrets that no workload reads"
  }

  validation {
    condition     = alltrue(flatten([for v in var.declaration : [for w in keys(v.readers) : contains(local.workloads, w)]]))
    error_message = "${join(", ", [for v in var.declaration : v.name if anytrue([for w in keys(v.readers) : !contains(local.workloads, w)])])} have a reader that is not a known workload"
  }

  validation {
    condition     = alltrue(flatten([for v in var.declaration : [for r in values(v.readers) : length(r.environments) > 0 && length(setsubtract(r.environments, v.environments)) == 0 && length(distinct(r.environments)) == length(r.environments)]]))
    error_message = "${join(", ", [for v in var.declaration : v.name if anytrue([for r in values(v.readers) : length(r.environments) == 0 || length(setsubtract(r.environments, v.environments)) > 0 || length(distinct(r.environments)) != length(r.environments)])])} have a reader in an environment that the entry does not name, in none, or in one twice"
  }

  validation {
    condition     = alltrue([for v in var.declaration : can(regex(local.name_pattern, v.name)) && alltrue([for r in values(v.readers) : can(regex(local.name_pattern, r.name))])])
    error_message = "${join(", ", [for v in var.declaration : v.name if !can(regex(local.name_pattern, v.name)) || anytrue([for r in values(v.readers) : !can(regex(local.name_pattern, r.name))])])} have an entry or reader name that does not start with A-Z or has a character outside A-Z, 0-9 and underscore"
  }
}
