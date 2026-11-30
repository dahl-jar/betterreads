output "variables" {
  value = { for v in var.declaration : v.name => {
    kind         = v.kind
    environments = v.environments
    readers      = v.readers
  } }
}
