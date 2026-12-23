<?php

declare(strict_types=1);

namespace App\Controller;

use App\Entity\User;
use App\Repository\LoginCodeRepository;
use App\Security\AccessTokenManager;
use Doctrine\ORM\EntityManagerInterface;
use Symfony\Component\HttpFoundation\JsonResponse;
use Symfony\Component\HttpFoundation\Request;
use Symfony\Component\HttpFoundation\Response;
use Symfony\Component\Routing\Attribute\Route;
use Symfony\Component\Security\Http\Attribute\CurrentUser;

#[Route('/v1', format: 'json')]
final readonly class AccountController
{
    #[Route('/health', methods: ['GET'])]
    public function health(): JsonResponse
    {
        return new JsonResponse(['status' => 'ok']);
    }

    #[Route('/me', methods: ['GET'])]
    public function show(#[CurrentUser] User $user): JsonResponse
    {
        return new JsonResponse(['email' => $user->getEmail()]);
    }

    /** Efface le compte. La base supprime en cascade ses appareils et ses sessions. */
    #[Route('/me', methods: ['DELETE'])]
    public function delete(
        #[CurrentUser] User $user,
        EntityManagerInterface $entityManager,
        LoginCodeRepository $codes,
    ): Response {
        $codes->forget($user->getEmail());
        $entityManager->remove($user);
        $entityManager->flush();

        return new Response(status: Response::HTTP_NO_CONTENT);
    }

    #[Route('/auth/logout', methods: ['POST'])]
    public function logout(Request $request, AccessTokenManager $tokens): Response
    {
        $header = (string) $request->headers->get('Authorization');
        $tokens->revoke(substr($header, \strlen('Bearer ')));

        return new Response(status: Response::HTTP_NO_CONTENT);
    }
}
