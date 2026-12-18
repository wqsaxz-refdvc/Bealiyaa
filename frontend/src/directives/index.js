import hasPermi from './hasPermi'
import hasRole from './hasRole'

export function setupDirectives(app) {
  app.directive('hasPermi', hasPermi)
  app.directive('hasRole', hasRole)
}
