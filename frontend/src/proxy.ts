import { type NextRequest, NextResponse } from "next/server";

/**
 * Redireciona antes de renderizar. É só conveniência de navegação: quem garante o
 * acesso é o backend. O cookie has_session não tem segredo; ele só diz que existe
 * um refresh token válido (o refresh_token em si só é enviado para /api/auth).
 */
const SESSION_COOKIE = "has_session";
const PUBLIC_PATHS = ["/login"];

export function proxy(request: NextRequest) {
  const hasSession = request.cookies.has(SESSION_COOKIE);
  const isPublic = PUBLIC_PATHS.includes(request.nextUrl.pathname);

  if (!hasSession && !isPublic) {
    return NextResponse.redirect(new URL("/login", request.url));
  }
  if (hasSession && isPublic) {
    return NextResponse.redirect(new URL("/inicio", request.url));
  }
  return NextResponse.next();
}

export const config = {
  // tudo, menos a API (repassada ao backend) e os arquivos estáticos
  matcher: ["/((?!api|_next/static|_next/image|favicon.ico).*)"],
};
