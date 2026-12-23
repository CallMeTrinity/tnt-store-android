<?php

declare(strict_types=1);

namespace App\Security;

use Symfony\Component\Security\Core\Exception\BadCredentialsException;
use Symfony\Component\Security\Http\AccessToken\AccessTokenHandlerInterface;
use Symfony\Component\Security\Http\Authenticator\Passport\Badge\UserBadge;

/** Retrouve le compte à partir de l'en-tête `Authorization: Bearer ...`. */
final readonly class AccessTokenHandler implements AccessTokenHandlerInterface
{
    public function __construct(private AccessTokenManager $tokens)
    {
    }

    public function getUserBadgeFrom(#[\SensitiveParameter] string $accessToken): UserBadge
    {
        $user = $this->tokens->find($accessToken)?->getUser()
            ?? throw new BadCredentialsException('Jeton inconnu ou expiré.');

        return new UserBadge($user->getUserIdentifier(), static fn () => $user);
    }
}
