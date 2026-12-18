import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { map } from 'rxjs';
import { AuthService } from './auth.service';

export const authGuard: CanActivateFn = (_route, state) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  return auth.ensureSession().pipe(
    map((authenticated) => authenticated
      ? true
      : router.createUrlTree(['/login'], { queryParams: { returnUrl: state.url } })
    )
  );
};

export const adminGuard: CanActivateFn = (_route, state) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  return auth.ensureSession().pipe(
    map((authenticated) => authenticated && auth.isAdmin()
      ? true
      : router.createUrlTree(authenticated ? ['/trains'] : ['/admin/login'], {
          queryParams: authenticated ? undefined : { returnUrl: state.url }
        })
    )
  );
};
